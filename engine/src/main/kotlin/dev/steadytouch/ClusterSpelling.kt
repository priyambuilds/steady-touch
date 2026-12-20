package dev.steadytouch

/**
 * Reconsider extra letters that survived the motor filter. Only delete contacts
 * with local supporting evidence. Keep the literal word available for rollback.
 */
internal object ClusterSpelling {
    private data class Run(val key:Char,val count:Int)
    private data class Path(val text:String,val changed:Boolean,val cost:Double,val skippedNeighbor:Boolean=false)

    fun repair(raw:String,words:Words,history:List<String>,physical:Map<String,Double>):String? {
        if(raw.length !in 4..20 || words.known(raw) || words.prefix(raw) || raw.toSet().size<2) return null
        val runs=mutableListOf<Run>()
        for(key in raw) {
            val count=if(runs.lastOrNull()?.key==key) runs.removeAt(runs.lastIndex).count else 0
            runs+=Run(key,count+1)
        }
        val contextual=PhraseRescue.pairs.filter { it.first()==history.lastOrNull() }.map { it.last() }
        val compressed=runs.map { it.key }.joinToString("")
        if(compressed.length==2 && compressed in contextual && runs.all { it.count in 2..3 })
            return compressed
        if(raw.toSet().size<3 || runs.any { it.count>4 }) return null
        val repeated=runs.count { it.count>1 }
        // Preserve isolated expressive stretches. A repeated neighbour alternating
        // around the same key is different evidence from two ordinary letters.
        if(repeated==1 && runs.any { it.count>=3 }) return null
        // A complete word from run compression outranks deleting another distinct letter.
        // With only one run leave this to the ordinary spelling and Space checks.
        if(repeated==1 && words.known(compressed)) return null
        val excursions=runs.indices.filter { i ->
            i+3<runs.size && runs[i].key==runs[i+2].key && runs[i+1].key==runs[i+3].key &&
                runs[i].key in words.neighbors(runs[i+1].key)
        }
        if(repeated==0 && excursions.isEmpty()) return null
        val expected=Language.expected(history)+contextual
        var beam=listOf(Path("",false,0.0))
        for((i,run) in runs.withIndex()) {
            val next=mutableMapOf<String,Path>()
            fun offer(p:Path) {
                if((p.text.isEmpty() || words.prefix(p.text)) && p.cost<(next[p.text]?.cost ?: Double.MAX_VALUE))
                    next[p.text]=p
            }
            for(path in beam) {
                // A doubled dictionary letter can consume two or more contacts.
                for(count in 1..minOf(run.count,2)) {
                    val text=path.text+run.key.toString().repeat(count)
                    offer(path.copy(text=text,cost=path.cost+.14*(run.count-count)))
                }
                if(excursions.any { i in it..it+3 })
                    offer(path.copy(cost=path.cost+.48))
                // A second error may be a stray neighbouring contact rather than a
                // duplicate. Require both a compressed run and an adjacent skip.
                if(!path.changed && !path.skippedNeighbor && repeated>0 && run.count==1) {
                    val adjacent=words.neighbors(run.key)
                    val penalty=when {
                        path.text.lastOrNull() in adjacent -> .64
                        runs.getOrNull(i+1)?.key in adjacent -> .85
                        else -> null
                    }
                    if(penalty!=null) offer(path.copy(cost=path.cost+penalty,skippedNeighbor=true))
                }
                if(!path.changed && !path.skippedNeighbor && repeated>=2) {
                    for(key in words.neighbors(run.key)) {
                        val text=path.text+key
                        if(expected.any { it.startsWith(text) } || physical.keys.any { it.startsWith(text) })
                            offer(Path(text,true,path.cost+1.0+.14*(run.count-1)))
                    }
                }
            }
            if(next.isEmpty()) return null
            beam=next.values.sortedBy { it.cost }.take(32)
        }
        val exactRun=beam.any { !it.changed && !it.skippedNeighbor && words.known(it.text) }
        val ranked=beam.mapNotNull { path ->
            val w=path.text
            if(w.length<3 || w.length>=raw.length || w.length*3<raw.length) return@mapNotNull null
            if(path.skippedNeighbor && (exactRun || w.length<4 || raw.length-w.length<2)) return@mapNotNull null
            if(repeated==1 && !path.skippedNeighbor && excursions.isEmpty()) return@mapNotNull null
            val freq=words.frequencyCost(w) ?: return@mapNotNull null
            if(path.changed && w !in expected && w !in physical) return@mapNotNull null
            w to path.cost+freq*.002-(if(w in expected) .55 else 0.0)
        }.sortedBy { it.second }
        val best=ranked.firstOrNull() ?: return null
        if(ranked.size>1 && ranked[1].second-best.second<.13) return null
        return best.first
    }
}
