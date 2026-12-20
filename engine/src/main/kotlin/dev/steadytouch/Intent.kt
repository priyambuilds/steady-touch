package dev.steadytouch

import kotlin.math.*

data class Trace(val length:Double=0.0, val reversals:Int=0, val peakSpeed:Double=0.0,
                 val peakAcceleration:Double=0.0, val pressure:Double=0.0, val area:Double=0.0)

/** Streaming features, including historical events. No need to retain individual sensor samples. */
class PathFeatures(private var last:Point, private var time:Long) {
    private var previous=Point(0.0,0.0)
    private var speed=0.0
    private var trace=Trace()
    fun add(p:Point,ms:Long,pressure:Double,area:Double) {
        if(ms<time || !p.squared.isFinite()) return
        val delta=p-last
        val dt=max(1L,ms-time)
        val length=sqrt(delta.squared)
        val v=length*1000/dt
        val turn=delta.x*previous.x+delta.y*previous.y < -.0009
        trace=Trace(trace.length+length,trace.reversals+if(turn) 1 else 0,
            max(trace.peakSpeed,v),max(trace.peakAcceleration,abs(v-speed)*1000/dt),
            pressure.takeIf { it.isFinite() } ?: 0.0,area.takeIf { it.isFinite() } ?: 0.0)
        if(length>.02) previous=delta
        last=p; time=ms; speed=v
    }
    fun result()=trace
}

/** Regularized logistic model. Prior is an engineering starting point, not measured odds. */
data class Motor(val weights:List<Double> = prior, val variance:Double=.105) {
    companion object {
        val prior=listOf(3.65,-2.6,-3.5,-.65,.68,.38,.18,.12,.08,.05,.05)
        fun features(a:Tap,b:Tap):List<Double> {
            val t=b.trace
            return listOf(1.0,((b.down-a.up)/200.0).coerceIn(0.0,2.0),
                min(1.6,sqrt((a.at(1)-b.at(1)).squared)),
                ((b.up-b.down)/180.0).coerceIn(0.0,2.0),
                if(a.key==b.key) 1.0 else 0.0, min(1.0,t.reversals/3.0),
                min(1.0,t.length),min(1.0,t.peakSpeed/20),min(1.0,t.peakAcceleration/5000),
                min(1.0,abs(t.pressure-a.trace.pressure)),min(1.0,abs(t.area-a.trace.area)))
        }
        fun fit(examples:List<Pair<List<Double>,Boolean>>,variance:Double):Motor {
            val w=prior.toMutableList()
            if(examples.count { it.second }>=2 && examples.count { !it.second }>=6) {
                repeat(32) {
                    val gradient=DoubleArray(w.size)
                    for((x,y) in examples) {
                        val err=(if(y) 1.0 else 0.0)-Motor(w).probability(x)
                        for(i in w.indices) gradient[i]+=err*x[i]
                    }
                    for(i in w.indices) w[i]=prior[i]+((w[i]-prior[i])*.94+
                        gradient[i]*.55/examples.size).coerceIn(-.85,.85)
                }
            }
            return Motor(w.toList(),variance.coerceIn(.055,.18))
        }
    }
    fun probability(x:List<Double>)=1.0/(1.0+exp(-weights.indices.sumOf { weights[it]*x[it] }))
}

data class Revision(val from:String,val to:String)

/** Competing paths score fresh keys, nearby keys and extra contacts. Only revise an owned suffix. */
class IntentEngine(private val profile:Profile?,private val options:Options=Options(),private val old:Boolean=false) {
    private var state=AdaptiveContext()
    val stability get()=state.instability
    val drift get()=state.shift
    private val direct=Decoder(profile,options)
    private data class Path(val text:String,val score:Double,val anchor:Tap?,val skipped:Int)
    private var paths=listOf(Path("",0.0,null,0))
    private var previous:Tap?=null
    private var count=0
    private var emitted=""
    var revision:Revision?=null
        private set
    var feedback:Feedback?=null
        private set
    var alternative:Char?=null
        private set
    fun boundary() {
        direct.clear(); state.boundary(); restart(); feedback=null; alternative=null; revision=null
    }
    fun clear() {
        direct.clear(); state=AdaptiveContext(); restart(); feedback=null; alternative=null; revision=null
    }
    private fun restart() {
        paths=listOf(Path("",0.0,null,0)); previous=null; emitted=""; count=0
    }
    fun decide(t:Tap,risk:Double=0.0,double:Boolean?=null,owned:String?=null,words:Words?=null):Decision {
        revision=null
        var initial=direct.decide(t,risk,double)
        feedback=direct.feedback
        alternative=direct.alternative
        val p=profile ?: return initial
        if(old || !options.repeats || options.strength<=0 || t.overlap || t.key !in centers ||
            p.window==0L || risk !in 0.0..0.34 || t.up<t.down || t.points.size<3 ||
            t.points.any { !it.squared.isFinite() } || (t.at(0)-t.at(1)).squared>.36 ||
            p.learning[t.key].repeatScale<.95) {
            restart(); return initial
        }
        state.observe(t,p,risk)
        if(count>=12 || previous?.let { t.down-it.up !in 0..550 }==true) restart()
        val recent=previous
        previous=t; count++
        val gap=recent?.let { t.down-it.up } ?: 999
        // When a valid double is still possible, retain its second contact. A third
        // contact is evaluated against the updated prefix. Never infer this from the prompt.
        if(double==true && recent?.key==t.key && initial==Decision.Suppress && gap>=0) {
            initial=Decision.Keep(t.key)
            feedback=null
        }
        // With no language evidence, a second precise center hit can be deliberate.
        // Keep it reversible and allow further contacts in the burst to be grouped.
        val center=centers.getValue(t.key)
        val deliberatePair=p.spread.isNotEmpty() && double==null && recent?.key==t.key &&
            gap>=0 && (t.at(1)-center).squared<.04 && (recent.at(1)-center).squared<.04 &&
            emitted.lastOrNull()==t.key && emitted.dropLast(1).lastOrNull()!=t.key
        if(deliberatePair && initial==Decision.Suppress) {
            initial=Decision.Keep(t.key)
            feedback=null
        }
        val point=t.at(p.mode)-state.shift
        fun distance(k:Char)=p.spatialCost(point,k)
        val keys=centers.keys.filter { it==t.key || options.aim && distance(it)<.65 }
            .sortedBy(::distance).take(3)
        val best=distance(keys.first())
        val candidates=mutableListOf<Path>()
        for(path in paths) {
            val anchor=path.anchor
            val delta=if(anchor==null) 10.0 else sqrt((anchor.at(1)-t.at(1)).squared)
            val extra=if(anchor==null || gap !in 0..225 || t.up-t.down>195 || delta>.92 ||
                t.down-anchor.up>1650 || path.skipped>=8 || p.learning[anchor.key].repeatScale<.95) .001
            else {
                val x=Motor.features(anchor,t).toMutableList()
                x[1]=gap/200.0
                var odds=p.motor.probability(x)
                odds+=state.instability*.23*(1-odds)
                if((double==true || deliberatePair) && gap>=0 && path.skipped==0) odds*=.18
                (odds*(1-risk)*(.5+options.strength/100.0)).coerceIn(.001,.99)
            }
            val returnTrip=path.skipped>0 && delta<.32 && anchor?.key==t.key && recent?.key!=t.key
            if(extra>.01) candidates+=Path(path.text,path.score-ln(extra)-
                (if(returnTrip) 1.45 else 0.0),anchor,path.skipped+1)
            for(k in keys) {
                val spatial=(distance(k)-best)/(2*p.motor.variance)
                val context=words?.transition(path.text,k) ?: 0.0
                candidates+=Path(path.text+k,path.score-ln(1-extra)+spatial+context,t,0)
            }
        }
        paths=candidates.sortedBy { it.score }.distinctBy { it.text to it.skipped }.take(16)
        val winner=paths.first()
        val margin=(paths.firstOrNull { it.text!=winner.text }?.score ?: 100.0)-winner.score
        val output=when(initial) {
            Decision.Suppress -> ""
            is Decision.Keep -> t.key.toString()
            is Decision.Replace -> initial.key.toString()
        }
        val before=emitted
        emitted+=output
        if(!deliberatePair && initial is Decision.Keep && winner.text==before && winner.skipped>0 && margin>.85-.26*state.instability &&
            gap<=200 && double!=true && (t.up-t.down)>0) {
            emitted=before
            alternative=null
            feedback=Feedback.Repeat(t.key,gap)
            return Decision.Suppress
        }
        // A short excursion and return can explain a previous contact better than two new keys.
        if(owned!=null && before.length>=2 && owned.endsWith(before) && margin>.72-.18*state.instability &&
            winner.skipped>=2 && winner.text==before.dropLast(1) && winner.text.last()==t.key &&
            before.last()!=t.key && gap<=155 && double!=true) {
            revision=Revision(before,winner.text)
            alternative=null; feedback=null; emitted=winner.text
            return Decision.Suppress
        }
        if(options.aim && initial is Decision.Keep && before.isNotEmpty() &&
            winner.text.length==before.length+1 && winner.text.startsWith(before) &&
            winner.text.last()!=t.key && margin>1.25 && state.shift.squared>.003 &&
            distance(winner.text.last())<.27 && distance(t.key)>.30 && gap>120 &&
            p.learning[t.key].caution==0.0 && options.strength>=45) {
            val resolved=winner.text.last()
            emitted=winner.text
            feedback=Feedback.Aim(t.key,resolved,t.at(p.mode))
            alternative=null
            return Decision.Replace(resolved)
        }
        return initial
    }
}
