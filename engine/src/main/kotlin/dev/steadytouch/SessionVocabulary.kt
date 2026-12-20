package dev.steadytouch

/** Explicit Undo only. Erased on editor change, hide, consent change or private entry. */
class SessionVocabulary {
    private val words=linkedSetOf<String>()
    fun clear()=words.clear()
    fun entries()=words.toList()
    fun rejected(restored:String,shown:String){
        val token=Regex("[a-z]+")
        val a=token.findAll(restored).map{it.value}.toList()
        val b=token.findAll(shown).map{it.value}.toList()
        if(a.size!=b.size)return
        for(i in a.indices)if(a[i]!=b[i] && a[i].length in 3..24 && editDistance(a[i],b[i])<=3){
            words.add(a[i])
            if(words.size>16)words.remove(words.first())
        }
    }
}
