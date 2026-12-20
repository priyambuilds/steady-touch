package dev.steadytouch

/** Require an explicit saved spelling, an unambiguous burst and a completed word. */
object PersonalReview {
    fun find(s:SentenceTrack.Snapshot,entries:List<String>,words:Words):PauseRepair?{
        if(entries.isEmpty())return null
        val allowed=entries.flatMap{it.split(" ")}.filter{it.length>=4}.toSet()
        val matches=Regex("[a-z]+").findAll(s.text).toList().takeLast(s.spans.size)
        if(matches.map{it.value}!=s.spans.map{it.visible})return null
        for((i,span) in s.spans.withIndex()){
            val raw=span.taps
            if(raw!=span.original || raw!=span.visible || raw in allowed || words.known(raw) || raw.length !in 5..40 ||
                span.deliberate.isNotEmpty() || matches[i].range.last==s.text.lastIndex)continue
            val target=raw.indices.filter{raw[it]==raw.getOrNull(it+1) && raw[it]==raw.getOrNull(it+2)}
                .map{raw.removeRange(it,it+1)}.distinct().singleOrNull{it in allowed} ?: continue
            return PauseRepair(s.text.replaceRange(matches[i].range,target),setOf(RepairKind.GROUP),1,2)
        }
        return null
    }
}
