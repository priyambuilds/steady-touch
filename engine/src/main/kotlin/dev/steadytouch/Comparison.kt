package dev.steadytouch

/** Voluntary exercises only. None of these paths gets the prompt. */
class Comparison(private val profile:Profile,private val options:Options,private val words:Words?,
                 private val phrases:List<String> = emptyList()) {
    private val contacts=mutableListOf<Contact>()
    private fun stream(p:Profile=profile,dictionary:Words?=words)=
        ContactStream(p,options,dictionary,unified=true,phrases={phrases})
    private var assisted=stream()
    val size get()=contacts.size
    val raw get()=contacts.joinToString("") { it.key.toString() }
    val output get()=assisted.result().output
    fun push(c:Contact) {
        if(size>=128) return
        contacts+=c
        assisted.push(c)
    }
    fun undo() {
        if(size==0) return
        contacts.removeAt(size-1)
        assisted=stream()
        contacts.forEach(assisted::push)
    }
    data class Result(val physical:String,val standard:String,val noMotion:String,val assisted:String,
                      val rawEdits:Int,val finalEdits:Int)
    fun score(target:String):Result {
        val physical=stream(dictionary=null)
        val plain=stream(starter)
        val noMotion=stream()
        for(c in contacts) {
            physical.push(c)
            plain.push(c)
            noMotion.push(c.copy(tap=c.tap?.copy(posture=0),motion=0.0))
        }
        return Result(physical.result().output,plain.result().output,noMotion.result().output,
            output,editDistance(target,raw),editDistance(target,output))
    }
}
