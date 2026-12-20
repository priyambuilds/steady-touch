package dev.steadytouch

/** Motion only changes review timing. It cannot select or delete letters. */
class ReviewLoad {
    private var last=-1L
    private var pressure=0
    var elevated=false
        private set
    fun reset(){last=-1L;pressure=0;elevated=false}
    fun observe(down:Long,overlap:Boolean,risk:Double){
        if(last>=0 && down-last !in 0..3000)reset()
        val rapid=last>=0 && down-last in 1..89
        last=down
        pressure=(pressure+if(rapid || overlap || risk in .42..1.0)2 else -1).coerceIn(0,12)
        if(pressure>=8)elevated=true
        if(pressure<=2)elevated=false
    }
}
