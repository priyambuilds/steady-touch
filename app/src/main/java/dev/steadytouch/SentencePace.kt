package dev.steadytouch

/** Session-only median. Ignore contact bursts and reading pauses. */
internal class SentencePace {
    private var last:Long?=null
    private val gaps=ArrayDeque<Long>()
    fun reset(){last=null;gaps.clear()}
    fun observe(time:Long){
        val gap=time-(last ?: time)
        last=time
        if(gap !in 95L..900L)return
        if(gaps.size==9)gaps.removeFirst()
        gaps.addLast(gap)
    }
    val delay get()=if(gaps.size<4)780L else (gaps.sorted()[gaps.size/2]*3).coerceIn(650L,1550L)
}

/** Anchor case to punctuation because a correction can change the length of earlier words. */
internal class SentenceCase {
    private val starts=mutableSetOf<Int>()
    fun clear()=starts.clear()
    private fun index(text:String)=text.count{it in ".?!\n"}
    fun atStart(text:String)=text.trimEnd(' ').lastOrNull() in listOf('.','?','!','\n')
    fun record(prefix:String,upper:Boolean){
        if(prefix.isEmpty() || atStart(prefix)){
            val n=index(prefix)
            starts.removeAll{it>=n}
            if(upper)starts.add(n)
        }
    }
    fun render(s:String):String{
        if(starts.isEmpty())return s
        var n=0
        var first=true
        return buildString{
            for(c in s){
                append(if(first && n in starts)c.uppercaseChar() else c)
                if(c in ".?!\n"){first=true;n++}else if(c!=' ')first=false
            }
        }
    }
}
