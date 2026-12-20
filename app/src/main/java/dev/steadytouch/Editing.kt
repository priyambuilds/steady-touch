package dev.steadytouch

internal object Editing {
    // Reject very short bounces. The user must explicitly opt into this shortcut.
    fun period(text:String,gap:Long):String? {
        if(gap !in 150L..550L || text.length<2 || !text.endsWith(' ') ||
            text[text.lastIndex-1] !in 'a'..'z')return null
        return (text.dropLast(1)+". ").takeIf(Composition::supported)
    }
    fun earlier(raw:String,shown:String):Boolean {
        val breakAt=shown.lastIndexOfAny(charArrayOf(' ','.','?','!','\n'))
        if(breakAt<1 || raw==shown)return false
        val suffix=shown.substring(breakAt)
        return suffix.length in 2..24 && raw.endsWith(suffix)
    }
    fun owned(start:Int,cursor:Int,confirmed:Int,length:Int)=
        start>=0 && cursor==confirmed && cursor==start+length
}

/** Retain the inverse only through literal appends to the same word. */
internal class EarlierEdit {
    private var before=""
    private var after=""
    fun clear(){before="";after=""}
    fun capture(literal:String,result:String){
        clear()
        if(Editing.earlier(literal,result) && dev.steadytouch.Composition.supported(literal) && dev.steadytouch.Composition.supported(result)){
            before=literal
            after=result
        }
    }
    fun inverse(current:String):String?{
        if(after.isEmpty())return null
        val extra=current.drop(after.length)
        if(!current.startsWith(after) || extra.length>24 || extra.any{it !in 'a'..'z'}){
            clear()
            return null
        }
        return (before+extra).takeIf{dev.steadytouch.Composition.supported(it) && Editing.earlier(it,current)}
    }
}
