package dev.steadytouch

/** Lab only. Keep a physical stream independent of every tentative spelling change. */
class AimDecoder(p:Profile,private val options:Options,models:V3Models?,private val words:Words?) {
    private val stream=SequenceV3(p,options,models,words,LabPolicy.AIM)
    private var prefix=""
    private var eligible=true
    private var previous=""
    fun push(contact:Contact):LabFrame {
        val frame=stream.push(contact)
        if(contact.key==' ' && contact.tap==null) {
            prefix=previous+" "
            eligible=true
            previous=prefix
            return frame.copy(output=prefix)
        }
        if(contact.motion>=.8 || frame.tree==null) eligible=false
        val token=frame.output.substringAfterLast(' ')
        val replacement=if(eligible && options.aim && options.strength>0)
            words?.repairLanding(token,options.repeats) else null
        previous=prefix+(replacement ?: token)
        return if(replacement!=null)
            frame.copy(output=previous,reason="Word repair",runner=prefix+token)
        else frame.copy(output=previous,runner=frame.runner?.let { prefix+it.substringAfterLast(' ') })
    }
}
