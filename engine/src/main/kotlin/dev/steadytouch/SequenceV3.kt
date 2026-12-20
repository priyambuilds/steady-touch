package dev.steadytouch

import kotlin.math.*

data class LabFrame(val output:String,val runner:String?,val margin:Double,val reason:String,
                    val tree:Double?=null,val gru:Double?=null,val gap:Long?=null,val offset:Double?=null)

// Timing is supporting evidence only. A slow double must not make other keys easier to erase.
internal fun Profile.repeatPrior(gap:Long?,same:Boolean,continuing:Boolean):Double{
    if(count<12 || window !in 65L..120L || gap==null || gap !in 0L..225L || !same)return 1.0
    val relative=(window-105L)/105.0
    return when{
        gap>=window && relative<0 -> 1.0+relative*.8
        continuing && gap<window && relative>0 -> 1.0+relative*.7
        else -> 1.0
    }
}

enum class LabPolicy { ORIGINAL, ADAPTIVE, BURST_ONLY, AGREEMENT_ONLY, NO_DOUBLE, NO_CENTER, NO_FALLBACK, TREE, GRU, AIM, UNIFIED }

/** Sequence decoder. No target, V2 decision or editor connection. Optional lexicon protects doubles. */
class SequenceV3(private val p:Profile,private val options:Options,private val models:V3Models?,private val words:Words?=null,
                 private val policy:LabPolicy=LabPolicy.ORIGINAL,
                 private val context:AdaptiveContext?=null) {
    private val unified=policy==LabPolicy.UNIFIED
    private data class Path(val text:String,val anchor:Tap?,val cost:Double,val drops:Int)
    private var paths=listOf(Path("",null,0.0,0))
    // Costs are relative to the displayed physical path. Never expose mutable search state.
    internal fun alternatives()=paths.map { PhysicalPath(it.text,it.cost) }
    private var shown=""
    private var prior:Tap?=null
    private var older:Tap?=null
    private var previousGap=3.0
    private val burst=BurstEvidence()
    private val hidden=DoubleArray(12)

    fun push(c:Contact):LabFrame {
        val t=c.tap
        val literal=shown+c.key
        fun pass(reason:String):LabFrame {
            shown=literal
            paths=listOf(Path(shown,null,0.0,0))
            burst.reset(); hidden.fill(0.0); prior=null; older=null; previousGap=3.0
            return LabFrame(shown,null,0.0,reason)
        }
        val m=models ?: return pass("Model unavailable")
        val last=prior
        if(t==null || t.overlap || t.key!=c.key || t.key !in centers || t.points.size<3 ||
            t.points.any { !it.squared.isFinite() } || t.down<0 || t.up<t.down ||
            (last!=null && t.down<last.up) || c.motion !in 0.0..1.0 || options.strength<=0)
            return pass("Literal boundary")
        val point=t.at(1)
        val error=point-centers.getValue(c.key)
        val gap=last?.let { t.down-it.up }
        fun distance(a:Tap?)=a?.let { sqrt((point-it.at(1)).squared).coerceAtMost(3.0) } ?: 3.0
        val x=doubleArrayOf(gap?.let { min(3.0,it/200.0) } ?: 3.0,min(2.0,(t.up-t.down)/180.0),
            distance(last),if(last?.key==c.key) 1.0 else 0.0,min(1.0,sqrt(error.squared)),
            last?.let { min(1.0,sqrt((it.at(1)-centers.getValue(it.key)).squared)) } ?: 0.0,
            distance(older),previousGap,error.x.coerceIn(-.5,.5),error.y.coerceIn(-.5,.5))
        previousGap=x[0]; older=last; prior=t
        val tree=m.tree(x)
        val gru=m.recurrent(x,hidden)
        val movement=1-c.motion
        val strength=(options.strength/50.0).coerceIn(.1,2.0)
        val extra=when(policy) {
            LabPolicy.TREE -> tree
            LabPolicy.GRU -> gru
            else -> tree*.65+gru*.35
        }.coerceIn(.001,.999)
        val adaptive=unified || policy==LabPolicy.ADAPTIVE || policy==LabPolicy.AIM
        val boost=if((adaptive || policy==LabPolicy.BURST_ONLY) && options.repeats && c.motion<.8)
            burst.observe(extra,gap?.takeIf { x[2]<1.5 }) else 0.0
        val variance=p.motor.variance.coerceIn(.055,.18)
        // Favor a stable landing when only the release crossed a nearby boundary.
        val landing=if((unified || policy==LabPolicy.AIM) && options.aim && c.motion<.8) {
            val start=t.at(0)
            val mean=t.at(2)
            val from=centers.minBy { (start-it.value).squared }
            val origin=from.value
            if(from.key!=c.key && (origin-centers.getValue(c.key)).squared<=1.26 &&
                (start-origin).squared<.32*.32 && (mean-origin).squared<.34*.34 &&
                (point-origin).squared<.75*.75) mean else null
        } else null
        fun spatial(k:Char):Double {
            if(unified) {
                val position=(landing ?: t.at(p.mode))-(context?.localShift(k) ?: Point(0.0,0.0))
                if(context?.unfamiliar==true) return (position-centers.getValue(k)).squared/(2*variance)
                return p.spatialCost(position,k)/(2*variance)
            }
            val diff=(landing ?: t.at(p.mode))-centers.getValue(k)-p.offset(k)
            return (diff.x*diff.x*p.axisWeight+diff.y*diff.y/p.axisWeight)/(2*variance)
        }
        val keys=if(options.aim) (centers.keys.sortedBy(::spatial).take(3)+c.key).distinct() else listOf(c.key)
        val nearest=keys.minOf(::spatial)
        // Two distinct, precise landings support an intentional transition even at high speed.
        // Decay continuously so contacts straddling a shared edge receive little protection.
        val centerEvidence=if(policy!=LabPolicy.NO_CENTER && last!=null && last.key!=c.key)
            8.0*exp(-(x[4]*x[4]+x[5]*x[5])/(2*.15*.15)) else 0.0
        // The motor prior can support an entire run, including different keys around one landing.
        // Score relative to the last emitted anchor, but use the most recent physical gap.
        val motorCosts=mutableMapOf<Tap,Double>()
        fun cluster(anchor:Tap):Double {
            if(!unified || gap==null || gap !in 0..225 || t.down-anchor.up>1750 ||
                c.motion>=.35 || t.up-t.down>195 || p.learning[c.key].repeatScale<.95) return 0.0
            val distance=distance(anchor)
            if(distance>.92) return 0.0
            val features=Motor.features(anchor,t).toMutableList()
            features[1]=gap/200.0
            val probability=p.motor.probability(features).coerceIn(.01,.99)
            val support=ln(probability/(1-probability)).coerceIn(0.0,2.5)
            return support*(1+(context?.instability ?: 0.0)*.5)*movement*strength.coerceAtMost(1.0)
        }
        val crossing=unified && last?.key==t.key && x[5]<.22 && x[2]>.4 &&
            keys.first()!=t.key && spatial(t.key)-nearest>1.2
        val stable=shown.dropLast(4)
        val choices=mutableListOf<Path>()
        for(path in paths) {
            if(!path.text.startsWith(stable)) continue
            val anchor=path.anchor
            val returning=anchor!=null && path.drops>0 && anchor.key==t.key && last?.key!=t.key
            val support=if(returning) 2.4*exp(-distance(anchor)*3.0-x[0]) else 0.0
            val timing=if(unified && c.motion<.35 && context?.unfamiliar!=true)
                p.repeatPrior(gap,last?.key==c.key,path.drops>0) else 1.0
            val odds=extra/(1-extra)*movement*strength*p.learning[c.key].repeatScale*timing
            val distant=unified && (crossing || gap==null || gap>350 || anchor==null || distance(anchor)>1.5 ||
                t.down-anchor.up>2000 || path.drops>=10)
            val dropCost=if(anchor==null || !options.repeats || odds<=0 || distant) Double.POSITIVE_INFINITY
                else -ln(odds)+.95+distance(anchor)*.32-support
            // A plausible double raises the cost of skipping, but cannot cause deletion.
            val plausible=words?.likelyDouble(path.text,c.key)
            val pair=unified && path.text.lastOrNull()==c.key && path.text.dropLast(1).lastOrNull()!=c.key &&
                (plausible==true || (plausible==null && x[4]<.2 && x[5]<.2 && last?.key==c.key && gap!=null && gap>=55))
            val protect=when {
                pair -> 9.0
                policy!=LabPolicy.NO_DOUBLE && plausible==true -> 4.5
                else -> 0.0
            }
            // Recent bursts are local. Never carry their odds into a protected double.
            val localBoost=if(protect>0 || boost==0.0) 0.0 else
                boost*movement*(1.5-distance(anchor)).coerceIn(0.0,1.0)
            if(dropCost.isFinite()) {
                // The first close pair is ambiguous. Add motor support only for
                // a continuing cluster, or an exceptionally short repeated touch.
                val continuing=path.drops>0 || (x[6]<.7 && x[7]<1.0) ||
                    (x[3]==1.0 && x[0]<.35 && x[1]<.25)
                val run=if(unified && continuing && anchor!=null && protect==0.0)
                    motorCosts.getOrPut(anchor) { cluster(anchor) } else 0.0
                choices+=Path(path.text,anchor,path.cost+dropCost+protect+centerEvidence-localBoost-run,path.drops+1)
            }
            for(k in keys) {
                val penalty=if(k==c.key) 0.0 else .6+c.motion*4+p.learning[c.key].caution
                val language=if(unified && options.aim) words?.transition(path.text,k) ?: 0.0 else 0.0
                choices+=Path(path.text+k,t,path.cost+spatial(k)-nearest+penalty+language,0)
            }
        }
        val sorted=choices.sortedBy { it.cost }.distinctBy { it.text to it.anchor?.down }
        val winner=sorted.first()
        val second=sorted.firstOrNull { it.text!=winner.text }
        val margin=second?.let { it.cost-winner.cost } ?: 0.0
        val fallback=sorted.first { it.text==literal }
        val uncertain=margin<.6 && policy!=LabPolicy.NO_FALLBACK
        // A tie over earlier text need not be a tie over the current contact.
        // Keep the displayed prefix if dropping is supported on that exact path too.
        val agreedDrop=if(uncertain && (adaptive || policy==LabPolicy.AGREEMENT_ONLY) && winner.drops>0 &&
            choices.none { it.drops==0 && it.cost-winner.cost<.6 })
            sorted.firstOrNull { it.text==shown && it.drops>0 && it.cost-winner.cost<.6 }
            else null
        val chosen=when {
            c.motion>=.8 -> fallback
            agreedDrop!=null -> agreedDrop
            uncertain -> fallback
            else -> winner
        }
        val reason=when {
            agreedDrop!=null && chosen==agreedDrop -> "Grouped by agreement"
            chosen!=winner -> "Uncertain · kept tap"
            !chosen.text.startsWith(shown) -> "Revised recent taps"
            chosen.text==shown -> "Grouped contact"
            chosen.text!=literal && landing!=null -> "Release slip"
            chosen.text!=literal -> "Adjusted aim"
            else -> "Kept tap"
        }
        shown=chosen.text
        val nextStable=shown.dropLast(4)
        paths=(sorted.filter { it.text.startsWith(nextStable) }.take(15)+chosen).distinct()
            .map { it.copy(cost=it.cost-chosen.cost) }
        return LabFrame(shown,if(chosen==winner) second?.text else winner.text,margin,reason,tree,gru,gap,sqrt(error.squared))
    }
}
