package dev.steadytouch

/** Keep at most the last 40 practice states. No timestamps, editor reads or persistence. */
internal class PracticeReplay{
    data class Frame(val taps:String,val result:String)
    private val frames=ArrayDeque<Frame>()
    fun add(taps:String,result:String){
        val frame=Frame(taps.takeLast(64),result.takeLast(64))
        if(frame==frames.lastOrNull() || taps.isEmpty() && result.isEmpty())return
        if(frames.size==40)frames.removeFirst()
        frames.addLast(frame)
    }
    fun snapshot()=frames.toList()
    fun clear()=frames.clear()
}
