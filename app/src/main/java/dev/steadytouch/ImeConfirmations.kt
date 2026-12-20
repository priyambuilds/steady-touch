package dev.steadytouch

/**
 * The editor can acknowledge several IME writes in one frame or report them one at a time.
 * Keep only explicitly dispatched caret ends for this composition. Never read editor text.
 */
internal class ImeConfirmations {
    private val waiting=ArrayDeque<Int>()
    var uncertain=false
        private set

    fun sent(end:Int) {
        if(waiting.size==8)waiting.removeFirst()
        waiting.addLast(end)
    }
    fun reset(){
        waiting.clear()
        uncertain=false
    }

    // A moved caret inside a span has a different composing end. Never defer it.
    fun intermediate(start:Int,expected:Int,next:Int,spanStart:Int,spanEnd:Int):Boolean {
        if(start>=0 && spanStart==start && next==spanEnd && next>start && next<expected &&
            waiting.lastOrNull()==expected && next in waiting){
            while(waiting.removeFirst()!=next) { /* coalesced by editor */ }
            uncertain=true
            return true
        }
        reset()
        return false
    }
}
