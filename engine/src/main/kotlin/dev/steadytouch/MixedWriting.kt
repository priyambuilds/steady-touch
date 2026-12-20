package dev.steadytouch

/** Routing hints only. No transliteration or language inference outside the paragraph. */
object MixedWriting {
    private val cues=("bhai kal aaj milte hai hain mein mujhe abhi tum ghar kya yaar nahi " +
        "theek kar aana jaldi chalo milenge chai thoda mera meri").split(' ').toSet()
    private val forms=("pahunch pahucha pahunchna karna karenge karungi chahiye chahie "+
        "batao bataunga milna milenge milte achha accha jaana jana aaunga aaungi "+
        "sakta sakti sakte kahaan kahan kaise thik theek waise mujhe").split(' ').toSet()
    fun active(s:SentenceTrack.Snapshot)=s.spans.any{it.taps in cues || it.visible in cues}
    fun alternatives(raw:String)=if(raw.length !in 5..24 || raw in forms)emptySet() else
        raw.indices.filter{it>0 && it<raw.lastIndex && raw[it]==raw[it-1] && raw[it]==raw[it+1]}
            .map{raw.removeRange(it,it+1)}.filter{it in forms}.toSet()
    fun review(s:SentenceTrack.Snapshot,saved:Set<String>):PauseRepair?{
        if(!active(s) || !Composition.supported(s.text))return null
        val ranges=Regex("[a-z]+").findAll(s.text).toList().takeLast(s.spans.size)
        if(ranges.map{it.value}!=s.spans.map{it.visible})return null
        for((i,part) in s.spans.withIndex()){
            if(part.original!=part.taps || part.visible!=part.taps || part.visible in saved || part.deliberate.isNotEmpty() ||
                ranges[i].range.last==s.text.lastIndex)continue
            val w=alternatives(part.taps).singleOrNull() ?: continue
            if(w in saved || s.spans.none{it.original==w && it.taps==w && it.visible==w})continue
            return PauseRepair(s.text.replaceRange(ranges[i].range,w),setOf(RepairKind.GROUP),1,2)
        }
        return null
    }
}
