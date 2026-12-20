package dev.steadytouch

import kotlin.math.*

/** GRU gate order and equations match experiments/v6/train.py (PyTorch r,z,n). */
internal class ContactAlignment private constructor(private val w:List<DoubleArray>) {
    companion object {
        val bundled by lazy {
            runCatching {
                val lines=checkNotNull(ContactAlignment::class.java.getResourceAsStream("/v6-alignment.txt"))
                    .bufferedReader().use { it.readLines() }
                require(lines.first()=="ST6 7 16")
                val weights=lines.drop(1).map { row -> row.split(' ').map(String::toDouble).toDoubleArray() }
                require(weights.map { it.size }==listOf(336,768,48,48,16,1))
                require(weights.all { it.all(Double::isFinite) })
                ContactAlignment(weights)
            }.getOrNull()
        }
    }
    fun probability(x:DoubleArray,h:DoubleArray):Double {
        fun project(row:Int,v:DoubleArray,j:Int):Double {
            var z=w[if(j==4) 5 else j+2][row]
            for(k in v.indices) z+=w[j][row*v.size+k]*v[k]
            return z
        }
        fun sigmoid(z:Double)=1/(1+exp(-z))
        fun gate(i:Int)=sigmoid(project(i,x,0)+project(i,h,1))
        val next=DoubleArray(16) { i ->
            val n=tanh(project(i+32,x,0)+gate(i)*project(i+32,h,1))
            val z=gate(i+16)
            n+(h[i]-n)*z
        }
        next.copyInto(h)
        return sigmoid(project(0,h,4))
    }
}

/** Preserve evidence even for contacts suppressed by the physical path.
 * A bounded vocabulary beam aligns each observed contact to emission or skip. */
internal class ContactBeam {
    private val hidden=DoubleArray(16)
    private var last:Tap?=null
    private data class Path(val word:String,val cost:Double,val indices:Long)
    private var paths=listOf(Path("",0.0,0L))
    private val keys=StringBuilder()
    private var slowRepeats=0
    private var uncertain=false

    fun clear() {
        hidden.fill(0.0); last=null; keys.clear(); slowRepeats=0; uncertain=false
        paths=listOf(Path("",0.0,0L))
    }

    fun push(t:Tap,words:Words,risk:Double) {
        val model=ContactAlignment.bundled ?: return
        if(keys.length>=60 || risk>=.35) { uncertain=true; return }
        val prev=last
        val gap=prev?.let { t.down-it.up } ?: 400L
        if(prev?.key==t.key && gap>350) slowRepeats++
        val pos=t.at(1)
        val distance=prev?.let { sqrt((it.at(1)-pos).squared) } ?: 0.0
        val pitch=prev?.let { sqrt((centers.getValue(it.key)-centers.getValue(t.key)).squared) } ?: 3.0
        val offset=sqrt((pos-centers.getValue(t.key)).squared)
        val probability=model.probability(doubleArrayOf(min(2.0,gap/200.0),(t.up-t.down)/150.0,
            min(3.0,distance),if(t.key==prev?.key) 1.0 else 0.0,min(3.0,pitch),offset,
            if(prev==null) 1.0 else 0.0),hidden).coerceIn(.01,.99)
        val bit=1L shl keys.length
        keys.append(t.key)
        last=t
        if(slowRepeats>=2 || uncertain) return
        val candidates=HashMap<String,Path>()
        fun offer(w:String,cost:Double,indices:Long) {
            if(cost<(candidates[w]?.cost ?: Double.MAX_VALUE)) candidates[w]=Path(w,cost,indices)
        }
        for(p in paths) {
            val emitted=p.word+t.key
            if(words.prefix(emitted)) offer(emitted,p.cost-ln(1-probability),p.indices or bit)
            val anchor=p.word.lastOrNull() ?: continue
            if(gap<=350 && (anchor==t.key || t.key in words.neighbors(anchor)) &&
                (probability>.12 || anchor==t.key)) {
                offer(p.word,p.cost-ln(probability)+if(anchor==t.key) .04 else .32,p.indices)
            }
        }
        paths=candidates.values.sortedBy { it.cost }.take(32)
    }

    fun candidate(filtered:String,words:Words,history:List<String>,alternates:Map<String,Double>):String? {
        if(filtered.length<3 || uncertain || slowRepeats>=2 || keys.length !in 4..60) return null
        val input=keys.toString()
        if(input.toSet().size<3 || words.known(input) || words.prefix(input)) return null
        val repeats=input.zipWithNext().count { it.first==it.second }
        val expressive=input.windowed(4).any { it.toSet().size==1 } && input.toSet().size==input.length-repeats
        if(expressive && input.groupingBy { it }.eachCount().count { it.value>1 }==1) return null
        val backup=if(input!=filtered && input.length<=20)
            ClusterSpelling.repair(input,words,history,alternates) else null
        if(backup!=null && backup!=filtered && repeats>=2 && !words.known(filtered)) return backup
        if(words.known(filtered) || words.known(input.replace(Regex("(.)\\1+"),"$1")) || input.length<5 || input.toSet().size<3) return null
        val expected=Language.expected(history)
        val valid=paths.mapNotNull { p ->
            val w=p.word
            val frequency=words.frequencyCost(w) ?: return@mapNotNull null
            if(w.length<4 || input.length-w.length<2 || w.length*3<input.length) return@mapNotNull null
            if(repeats==0 && input.length-w.length<3) return@mapNotNull null
            val score=p.cost+frequency*.003-(if(w in expected) 1.1 else 0.0)
            w to score
        }.sortedBy { it.second }
        val first=valid.firstOrNull() ?: return null
        if(valid.size>1 && valid[1].second-first.second<.65) return null
        if(first.second>input.length*.95+1.0) return null
        return first.first
    }
    fun original()=keys.toString().takeUnless { uncertain || slowRepeats>=2 }
}
