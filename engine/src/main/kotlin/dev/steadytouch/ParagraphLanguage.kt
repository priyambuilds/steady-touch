package dev.steadytouch

/** A verifier can choose only this exact edit or abstain. No generated text is inserted. */
data class GrammarChoice(val literal:String,val alternate:String,val result:String){
    fun accept(choice:String?):PauseRepair? =
        if(choice==alternate) PauseRepair(result,emptySet(),1,2) else null
}

object ParagraphLanguage {
    private val agreement=mapOf("i" to "am","he" to "is","she" to "is","it" to "is",
        "we" to "are","they" to "are","you" to "are")
    private val mixed="hai hain kal nahi kya aaj main mein mujhe abhi tum hum milte theek haan karo".split(' ').toSet()
    private val pair=Regex("""\b(i|you|we|they|he|she|it) (is|are|am|have|has|was|were)\b""")
    fun propose(text:String,saved:Set<String>):GrammarChoice?{
        if(!Composition.supported(text))return null
        val start=Composition.start(text)
        val active=text.drop(start)
        val words=Regex("[a-z]+").findAll(active).map{it.value}.toList()
        if(words.size<3 || words.any{it in mixed || it in saved || it in setOf("no","never","not","none","if","wish","unless")})return null
        for(m in pair.findAll(active)){
            val subject=m.groupValues[1]
            val verb=m.groupValues[2]
            val singular=subject in listOf("he","she","it")
            val fixed=when(verb){
                "has","have" -> if(singular)"has" else "have"
                "was","were" -> if(singular || subject=="i")"was" else "were"
                else -> agreement.getValue(subject)
            }
            if(verb==fixed || m.range.last==active.lastIndex)continue
            val begin=m.range.last+1-verb.length
            // Keep a bounded slice and avoid cutting a word at either end.
            var a=maxOf(0,begin-100)
            var b=minOf(active.length,begin+120)
            while(a>0 && active[a-1].isLetter())a--
            while(b<active.length && active[b].isLetter())b++
            val candidate=active.replaceRange(begin,begin+verb.length,fixed)
            return GrammarChoice(active.substring(a,b),candidate.substring(a,b+fixed.length-verb.length),
                text.take(start)+candidate).takeIf{Composition.supported(it.result)}
        }
        // Exclude ambiguous pronunciation, conditional fragments and incomplete words.
        val article=Regex("""\b(a|an) ([a-z]{3,})\b""")
        for(m in article.findAll(active)){
            if(m.range.last==active.lastIndex)continue
            val noun=m.groupValues[2]
            if(noun !in setOf("apple","egg","orange","idea","answer","office","appointment","umbrella","book","meeting","train","ticket","table","dog","bus","house","friend","car","message"))continue
            if(noun.startsWith("uni") || noun.startsWith("one") || noun.startsWith("euro") ||
                noun.startsWith("herb") || noun.startsWith("hon") || noun.startsWith("hour") ||
                Language.protect(noun))continue
            val form=if(noun.first() in "aeiou")"an" else "a"
            if(form!=m.groupValues[1])return edit(text,start,active,m,form+" "+noun)
        }
        val phrase=Regex("""\b(listen at the music|depend of the weather|interested on the project)\b""")
        val match=phrase.find(active) ?: return null
        if(match.range.last==active.lastIndex)return null
        return edit(text,start,active,match,match.value.replace(" at "," to ").replace(" of "," on ").replace(" on the project"," in the project"))
    }
    private fun edit(text:String,start:Int,active:String,m:MatchResult,fixed:String):GrammarChoice?{
        val next=active.replaceRange(m.range,fixed)
        val begin=maxOf(0,m.range.first-92)
        val end=minOf(active.length,m.range.last+96)
        return GrammarChoice(active.substring(begin,end),next.substring(begin,end+fixed.length-m.value.length),
            text.take(start)+next).takeIf{Composition.supported(it.result)}
    }
}
