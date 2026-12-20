package dev.steadytouch

import kotlin.math.*

data class Contact(val key:Char,val tap:Tap?,val motion:Double=0.0)
data class ResultLine(val output:String,val skipped:Int,val revisions:Int)

class ContactStream(p:Profile,opts:Options,private val words:Words?,old:Boolean=false,private val unified:Boolean=false,phrases:()->List<String> = {emptyList()}) {
    private val decoder=TypingEngine(p.ready(),opts,legacy=!unified || old,old=old,phrases=phrases)
    fun contenders()=decoder.contenders()
    private val text=StringBuilder()
    val instability get()=decoder.stability
    val shift get()=decoder.drift
    var skipped=0
    var revisions=0
    fun push(contact:Contact) {
        val (key,t,risk)=contact
        if(t==null) {
            if(key in " .?!\n") {
                if(unified) {
                    val token=text.toString().takeLast(Composition.LIMIT)
                    decoder.onSpace(token,words,key)?.let { text.replace(text.length-token.length,text.length,it) }
                }
                decoder.boundary()
            } else decoder.clear()
            text.append(key)
            return
        }
        val prefix=if(unified) text.toString().takeLast(Composition.LIMIT)
            else text.toString().substringAfterLast(' ')
        val d=decoder.decide(t,risk,words?.likelyDouble(prefix,key),prefix,words)
        val change=decoder.revision
        if(change!=null) {
            text.replace(text.length-change.from.length,text.length,change.to)
            skipped+=maxOf(0,change.from.length-change.to.length+1)
            revisions++
        } else when(d) {
            Decision.Suppress -> skipped++
            is Decision.Keep -> text.append(key)
            is Decision.Replace -> text.append(d.key)
        }
    }
    fun result()=ResultLine(text.toString(),skipped,revisions)
}

fun replayContacts(input:List<Contact>,p:Profile,opts:Options,words:Words?,old:Boolean=false,unified:Boolean=false):ResultLine {
    val stream=ContactStream(p,opts,words,old,unified)
    input.forEach(stream::push)
    return stream.result()
}

/** Weighted alignment is only used AFTER submission. A target never enters the live decoder. */
class CalibrationFit {
    private val labels=mutableListOf<Label>()
    private val doubles=mutableListOf<Long>()
    private val pairs=mutableListOf<Pair<List<Double>,Boolean>>()
    fun add(target:String,input:List<Contact>) {
        val m=target.length
        val n=input.size
        if(n !in 1..96 || m !in 1..32) return
        val cost=Array(m+1){DoubleArray(n+1){1e6}}
        val step=Array(m+1){IntArray(n+1)}
        cost[0][0]=0.0
        fun relax(i:Int,j:Int,v:Double,op:Int) {
            if(v<cost[i][j]) { cost[i][j]=v; step[i][j]=op }
        }
        for(i in 0..m) for(j in 0..n) {
            val c=cost[i][j]
            if(i<m) relax(i+1,j,c+1.4,1)
            if(j==n) continue
            val t=input[j].tap
            val prev=input.getOrNull(j-1)?.tap
            val close=t!=null && prev!=null && t.down-prev.up in 0..200 &&
                (t.at(1)-prev.at(1)).squared<.81
            relax(i,j+1,c+if(close) .55 else 1.2,2)
            if(i<m) {
                val center=centers[target[i]]
                val d=when {
                    center!=null && t!=null -> min(3.0,(t.at(1)-center).squared*1.6)
                    target[i]==input[j].key -> 0.0
                    else -> 4.0
                }
                relax(i+1,j+1,c+d,3)
            }
        }
        if(cost[m][n]>max(m,n)*.88) return
        val map=IntArray(n){-1}
        var i=m; var j=n
        while(i+j>0) when(step[i][j]) {
            1 -> i--
            2 -> j--
            3 -> map[--j]=--i
            else -> return
        }
        var anchor:Tap?=null
        var lastIndex=-1
        for(k in input.indices) {
            val t=input[k].tap
            if(t==null || t.overlap) { anchor=null; continue }
            val index=map[k]
            val key=target.getOrNull(index)
            val a=anchor
            val previous=input.getOrNull(k-1)?.tap
            val gap=if(previous!=null) t.down-previous.up else -1
            val dist=key?.let { centers[it] }?.let { (t.at(1)-it).squared } ?: 10.0
            if(a!=null && gap in 0..300 && (t.at(1)-a.at(1)).squared<2.25 &&
                (index<0 || dist<.48 && index==lastIndex+1)) {
                val x=Motor.features(a,t).toMutableList()
                x[1]=gap/200.0
                pairs.add(x to (index<0))
                if(index>=0 && target.getOrNull(lastIndex)==key && a===previous && gap>0) doubles+=gap
            }
            if(index>=0) {
                if(dist<.48 && key!=null) {
                    labels+=Label(key,t)
                    anchor=t; lastIndex=index
                } else anchor=null
            }
        }
    }
    fun fit(personal:Boolean=false):Profile? {
        val p=Trainer.fit(labels,doubles) ?: return null
        val variance=labels.map { (it.tap.at(p.mode)-centers.getValue(it.expected)-p.bias).squared }.average()/2
        val fitted=p.ready().copy(offsets=centers.keys.associateWith { p.offsets[it] ?: p.bias },motor=Motor.fit(pairs,(variance*labels.size+.105*12)/(labels.size+12)))
        return if(personal) fitted.withTouchMap(labels) else fitted
    }
    // Provisional only. Sparse observations never become a saved profile.
    fun preview(base:Profile):Profile? {
        if(labels.size<6 || labels.map { it.expected }.distinct().size<4) return null
        val points=labels.map { it.tap.at(base.mode)-centers.getValue(it.expected) }
        val residual=points.fold(Point(0.0,0.0),Point::plus)*(1.0/points.size)
        if(!residual.squared.isFinite() || residual.squared>.36) return null
        val delta=(residual-base.bias)*.45
        val adjusted=centers.keys.associateWith { k ->
            val v=(base.offsets[k] ?: base.bias)+delta
            v*min(1.0,.4/max(.001,sqrt(v.squared)))
        }
        return base.copy(offsets=adjusted)
    }
    fun sufficient():Boolean {
        if(labels.size<22 || labels.map { it.expected }.distinct().size<20) return false
        val p=Trainer.fit(labels,doubles) ?: return false
        return labels.map { (it.tap.at(p.mode)-centers.getValue(it.expected)-p.bias).squared }.average()<.045
    }
    fun discard() { labels.clear(); doubles.clear(); pairs.clear() }
    val extras get()=pairs.count { it.second }
}

data class Score(val raw:Int,val prior:Int,val current:Int,val candidate:Int,val length:Int,
                 val filtered:Int,val revisions:Int,val contacts:Int)

class Trial(val base:Profile,val opts:Options,val words:Words?,val personal:Boolean=false,private val adaptiveLength:Boolean=false) {
    var prompts=if(personal) listOf("quick brown","fox jumps","lazy dog","six blue hats","zvxp","coffee","kal milte hai")
        else listOf("map","coffee","send a text","quick brown","book time","vxnp","call me soon")
    private set
    var trainCount=4
        private set
    private val training=CalibrationFit()
    private val fit=ContextFit()
    fun confirmedProfile(learn:Boolean):Profile?=candidate?.let {
        if(learn && personal && canSave) it.copy(learning=fit.learned()) else it
    }
    val scores=mutableListOf<Score>()
    var doubles=0
    var keptDoubles=0
    var backspaces=0
    val latency=mutableListOf<Long>()
    val index get()=scores.size
    val done get()=index==prompts.size
    var candidate:Profile?=null
        private set
    val validation get()=scores.drop(trainCount)
    private var validationLoss=false
    private var fittedExtras=0
    val canSave get()=done && candidate!=null &&
        (!personal || (!validationLoss && doubles==keptDoubles && opts.aim && opts.strength>0)) && validation.sumOf { it.candidate } <
        validation.sumOf { it.current } && validation.all { it.candidate<=it.current && it.candidate<=it.raw }
    var preview:Profile?=null
        private set
    fun stream()=ContactStream(candidate ?: preview ?: base,opts,words,unified=personal)
    fun live(input:List<Contact>)=replayContacts(input,candidate ?: preview ?: base,opts,words,unified=personal)
    fun submit(input:List<Contact>) {
        require(!done && input.size in 1..96)
        val target=prompts[index]
        val raw=input.map { it.key }.joinToString("")
        val prior=replayContacts(input,base,opts,words,true)
        val current=replayContacts(input,base,opts,words,unified=personal)
        val output=live(input)
        fun errors(s:String)=editDistance(target,s)
        if(index<trainCount) {
            if(personal && input.none { it.motion>=.35 || it.tap?.overlap==true }) fit.observe(target,raw)
            training.add(target,input)
            if(personal && adaptiveLength && index==2 && training.sufficient()) {
                trainCount=3
                prompts=prompts.take(3)+prompts.drop(4)
            }
            if(personal) preview=if(index+1<trainCount) training.preview(base) else null
            if(index==trainCount-1) {
                candidate=training.fit(personal)
                fittedExtras=training.extras
                training.discard()
            }
        }
        if(index>=trainCount) {
            if(labErrors(target,output.output).missing>labErrors(target,current.output).missing)
                validationLoss=true
            for(i in 1 until target.length) if(target[i]==target[i-1]) {
                doubles++
                if(target.substring(i-1,i+1) in output.output) keptDoubles++
            }
        }
        scores+=Score(errors(raw),errors(prior.output),errors(current.output),errors(output.output),
            target.length,output.skipped,output.revisions,input.size)
    }
    fun report()="trial submitted=$index learnedExtras=${training.extras+fittedExtras} fitted=${candidate!=null} save=$canSave "+
        scores.mapIndexed { i,s -> "${i+1}=$s" }.joinToString(" ")
}
