package dev.steadytouch

/** Only rebase a physically redundant run in a closed word.
 * Context-sensitive decisions must be rescored on the current draft. */
object AppendReview {
    fun merge(old:String,current:String,proposal:PauseRepair):PauseRepair?{
        if(!old.endsWith(' ') || !current.startsWith(old) || current.length<=old.length ||
            Composition.start(old)!=Composition.start(current) || !Composition.supported(current) ||
            !proposal.text.endsWith(' ') || proposal.changed!=1 || !proposal.text.startsWith(old.take(Composition.start(old))))return null
        val tokens=Regex("[a-z]+")
        val a=tokens.findAll(old).toList()
        val b=tokens.findAll(proposal.text).toList()
        if(a.size!=b.size)return null
        val i=a.indices.singleOrNull{a[it].value!=b[it].value} ?: return null
        val from=a[i].value
        val to=b[i].value
        if(from.length<=to.length || to.length<3 || !Regex("([a-z])\\1{2,}").containsMatchIn(from) ||
            from.replace(Regex("([a-z])\\1+"),"$1")!=to.replace(Regex("([a-z])\\1+"),"$1") ||
            old.replaceRange(a[i].range,to)!=proposal.text)return null
        return proposal.copy(text=proposal.text+current.drop(old.length))
    }
}
