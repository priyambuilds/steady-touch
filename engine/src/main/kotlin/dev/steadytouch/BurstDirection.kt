package dev.steadytouch

/** A word path that explains a fully displaced string, including physical
 * rebounds. No unconstrained insertions. Every emitted letter is adjacent. */
internal class BurstDirection(private val words:Words,private val short:Set<String>) {
    private data class State(val text:String,val axis:Int)
    private val axes=listOf(Point(1.0,0.0),Point(-1.0,0.0),Point(0.0,1.0),Point(0.0,-1.0))
    private val inverse=centers.mapValues { (observed,position)->
        words.neighbors(observed).map { intended->
            val p=centers.getValue(intended)
            val axis=axes.indices.minBy { (p+axes[it]-position).squared }
            intended to axis
        }
    }
    fun alternatives(raw:String,frames:Array<FloatArray>,start:Int):List<Pair<String,Double>>{
        if(raw.length !in 4..18 || raw.toSet().size<3)return emptyList()
        val beams=Array(raw.length+1){mutableMapOf<State,Double>()}
        beams[0][State("",-1)]=0.0
        for((i,c) in raw.withIndex()){
            val logits=frames[start+i]
            val legal=inverse.getValue(c)
            val top=legal.maxOf{logits[it.first-'a'+2]}
            for((state,value) in beams[i].entries.sortedBy{it.value}.take(90)){
                for((k,axis) in legal){
                    val text=state.text+k
                    if(!words.prefix(text) && (text.length>2 || text !in short))continue
                    val next=State(text,axis)
                    val cost=value+(if(state.axis<0 || state.axis==axis)0.0 else .66)+
                        .33*(top-logits[k-'a'+2]).coerceIn(0f,6f)
                    fun push(at:Int,price:Double){
                        if(price<(beams[at][next] ?: Double.MAX_VALUE))beams[at][next]=price
                    }
                    push(i+1,cost)
                    if(raw.getOrNull(i+1)==c)push(i+2,cost+.28)
                    if(raw.getOrNull(i+2)==c && raw[i+1] in words.neighbors(k))push(i+3,cost+.49)
                }
            }
        }
        return beams.last().mapNotNull { (s,cost)->
            val frequency=words.frequencyCost(s.text) ?: return@mapNotNull null
            if(frequency>455 || s.text.length<3 || s.text.length*2<raw.length)return@mapNotNull null
            s.text to cost+(frequency-350)*.009
        }.sortedBy{it.second}.take(4)
    }
}
