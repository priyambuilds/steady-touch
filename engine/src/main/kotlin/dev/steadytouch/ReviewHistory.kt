package dev.steadytouch

class ReviewHistory {
    private class Change(val before:String,val after:String)
    private val stack=ArrayDeque<Change>()
    fun clear()=stack.clear()
    fun record(before:String,after:String){
        if(previous(before)==null)clear()
        if(stack.size==3)stack.removeFirst()
        stack.addLast(Change(before,after))
    }
    fun previous(text:String):String?{
        val last=stack.lastOrNull() ?: return null
        if(!text.startsWith(last.after) || Composition.start(text)!=Composition.start(last.after))return null
        return (last.before+text.drop(last.after.length)).takeIf{Composition.supported(it)}
    }
    fun restored(from:String,to:String):String?{
        if(previous(from)!=to){clear();return null}
        stack.removeLast()
        return previous(to)
    }
}

object ReviewSafety {
    private val critical=("no never not none cannot dont wont cant without stop cancel delete pay send accept reject "+
        "yes zero one two three four five six seven eight nine ten hundred thousand million").split(' ').toSet()
    fun allows(old:String,next:String,saved:Set<String>):Boolean {
        if(!Composition.supported(next) || old==next || !next.startsWith(old.take(Composition.start(old))))return false
        fun locks(s:String)=Regex("[a-z]+").findAll(s).map{it.value}
            .filter{it in critical || it in saved || Language.protect(it)}.toList()
        return locks(old)==locks(next) && old.filter{it in ".?!\n"}==next.filter{it in ".?!\n"}
    }
}
