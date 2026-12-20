package dev.steadytouch

/** A second reading of the original contacts, independent of which repeats
 * the motor path already removed. Never invent a letter from a pause. */
internal object BurstVariants {
    fun compact(input:String,words:Words):String? {
        if(input.length !in 5..24 || words.known(input) || words.prefix(input)) return null
        val stem=StringBuilder()
        var runs=0
        var count=0
        for(c in input) {
            if(stem.lastOrNull()==c) {
                if(++count==2) runs++
                if(count>4) return null
            } else {
                count=1
                stem.append(c)
            }
        }
        if(runs<2 || stem.length !in 4..15 || stem.toSet().size<3) return null
        return stem.toString()
    }

    // At most one nearby slip and one omission, after grouping runs.
    // Require four independent letters for a combined error.
    fun fits(stem:String,word:String,words:Words):Boolean {
        val goal=buildString { for(c in word) if(lastOrNull()!=c) append(c) }
        if(goal.length==stem.length-1 && goal.length>=4) {
            return stem.indices.any { i ->
                val near=words.neighbors(stem[i])
                (stem.getOrNull(i-1) in near || stem.getOrNull(i+1) in near) &&
                    stem.removeRange(i,i+1)==goal
            }
        }
        if(goal.length !in stem.length..stem.length+1) return false
        fun matches(skip:Int):Boolean {
            var slips=0
            for(i in stem.indices) {
                val c=goal[if(i>=skip) i+1 else i]
                if(stem[i]!=c && (c !in words.neighbors(stem[i]) || ++slips>1)) return false
            }
            return true
        }
        return if(goal.length==stem.length) matches(stem.length) else goal.indices.any(::matches)
    }

    fun repair(input:String,filtered:String,words:Words):String? {
        if(words.known(filtered) || words.prefix(filtered)) return null
        val stem=compact(input,words) ?: return null
        if(stem.length<5 || words.known(stem) || words.prefix(stem)) return null
        // Require a unique dictionary interpretation. Include genuine doubles
        // among competitors so repeated letters do not silently disappear.
        val options=mutableSetOf<String>()
        fun offer(s:String) {
            if(words.frequencyCost(s)!=null) options+=s
        }
        for(i in stem.indices) {
            if(i>0) offer(stem.replaceRange(i-1,i+1,"${stem[i]}${stem[i-1]}"))
            for(k in words.neighbors(stem[i])) offer(stem.replaceRange(i,i+1,k.toString()))
            if("${stem[i]}${stem[i]}" in input) offer(stem.replaceRange(i,i+1,"${stem[i]}${stem[i]}"))
            if(options.size>1) return null
        }
        return options.singleOrNull()?.takeUnless { SentenceContext.protected(it) }
    }
}
