package dev.steadytouch

/** Detect a coherent one-key displacement from several independent words.
 * Try all axes. Boundary keys can collide, so never force an ambiguous inverse. */
internal object DirectionalRepair {
    private val inverses=listOf(Point(1.0,0.0),Point(-1.0,0.0),Point(0.0,1.0),Point(0.0,-1.0)).map { axis->
        centers.keys.groupBy { c->
            val target=centers.getValue(c)+axis
            centers.keys.filter { it!=c }.minBy { (centers.getValue(it)-target).squared }
        }
    }

    fun decode(raw:List<String>,words:Words,short:Set<String>):List<String?>? {
        if(raw.size<4 || raw.sumOf{it.length}<14)return null
        val options=inverses.map { inverse->
            raw.map { source->
                var choices=listOf("")
                for(c in source){
                    val keys=inverse[c].orEmpty()
                    choices=choices.flatMap{prefix->keys.map { prefix+it }}
                        .filter { it.length<=2 || words.prefix(it) }.take(64)
                    if(choices.isEmpty())break
                }
                fun cost(w:String)=if(w in short)290 else words.frequencyCost(w) ?: 999
                val matches=choices.filter { cost(it)<=465 }.sortedBy(::cost)
                matches.firstOrNull()?.takeIf { matches.size==1 || cost(matches[1])-cost(it)>=85 }
            }
        }.sortedByDescending { list->list.filterNotNull().sumOf { it.length } }
        val first=options.first()
        val score=first.filterNotNull().sumOf { it.length }
        if(first.filterNotNull().distinct().size<4 || score*4<raw.sumOf{it.length}*3 ||
            score-options[1].filterNotNull().sumOf{it.length}<7)return null
        return first
    }
}
