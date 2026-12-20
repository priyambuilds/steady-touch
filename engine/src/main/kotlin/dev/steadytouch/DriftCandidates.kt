package dev.steadytouch

/** Pause worker only. Align a run of mixed direction errors to dictionary
 * prefixes. No target, text history or prompt-specific substitution table. */
internal class DriftCandidates(private val words:Words) {
    fun search(raw:String,landings:List<Map<Char,Double>>,severe:Boolean,offer:(String,Double)->Unit) {
        if(raw.length !in 5..16 || raw.toSet().size<3)return
        var beam=mapOf("" to 0.0)
        for((i,c) in raw.withIndex()){
            val evidence=landings.getOrNull(i).orEmpty()
            val near=words.neighbors(c)
            val paths=mutableMapOf<String,Double>()
            fun add(w:String,cost:Double){
                if(cost<=3.4 && cost<(paths[w] ?: 4.0) && words.prefix(w))paths[w]=cost
            }
            for((w,score) in beam){
                val last=w.lastOrNull()
                add(w+c,score)
                // Follow the physical return even if the preceding emission
                // itself was a substitution or the beam consumed a bounce.
                if(severe && i>0 && c==raw[i-1])add(w,score+.07)
                if(severe && i>=2 && c==raw[i-2] && raw[i-1] in near)add(w,score+.09)
                if(last==c)add(w,score+.07)
                else if(last in near || raw.getOrNull(i+1) in near)
                    add(w,score+if(last!=null && last==raw.getOrNull(i+1)) .18 else .49)
                for(k in near){
                    val support=evidence[k] ?: 0.0
                    add(w+k,score+.88-minOf(.48,support*.85))
                }
                if(severe && score<=1.6 && w.length>=2 && i<raw.lastIndex){
                    // One omitted internal letter, supported by the next touch.
                    for(k in 'a'..'z')if(words.prefix(w+k))add(w+k+c,score+1.15)
                }
                if(last==c && raw.getOrNull(i+1)!=c)continue
                if(score<=2.7)add(w+c+c,score+.7)
            }
            if(paths.isEmpty())return
            beam=paths.entries.sortedBy{it.value}.take(if(severe) 80 else 48).associate{it.toPair()}
        }
        for((w,cost) in beam){
            val frequency=words.frequencyCost(w) ?: continue
            if(frequency>455 || w.length<3 || w.length*2<raw.length || cost>w.length*(if(severe) .66 else .51))continue
            val penalty=if(severe && w.length>=4 && frequency<=420 && w.any { it in raw })
                .18+cost*.34+(frequency-380)*.002 else .32+cost*.47+(frequency-380)*.002
            offer(w,penalty)
        }
    }
}
