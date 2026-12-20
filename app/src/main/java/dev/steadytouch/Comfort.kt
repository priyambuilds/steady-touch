package dev.steadytouch

import kotlin.math.*

internal data class Comfort(val fit:KeyboardFit, val letters:Int, val gap:Int){
    companion object {
        /** Conservative trial only. A user has to compare layouts and explicitly approve it. */
        fun propose(old:Comfort, limits:KeyboardFit.Limits, profile:Profile?, repairs:Int=0):Comfort{
            val y=profile?.spread?.values?.map { it.y }?.average()?.takeIf { it.isFinite() } ?: 0.0
            val bias=profile?.bias?.y ?: 0.0
            val vertical=y>.105 || abs(bias)>.15
            if(!vertical && repairs==0)return old
            val extra=when{
                vertical && repairs>=3 -> 12
                vertical || repairs>=3 -> 8
                else -> 4
            }
            // Downward on screen is positive. Lower the keyboard when landings are below center.
            val lift=old.fit.lift-(bias*old.fit.pitch).roundToInt().coerceIn(-12,12)
            return Comfort(limits.fit(old.fit.pitch+extra,lift),min(29,old.letters+if(vertical)2 else 1),
                if(repairs>=3)1 else old.gap)
        }
    }
}

internal class TrackMotion(private var x:Float,private var y:Float,private val fit:GestureFit=GestureFit()){
    /** Independent detents with a dead zone. Never replay a backlog of moves after a dropped frame. */
    fun move(nx:Float,ny:Float,emit:(Int,Int)->Unit){
        val h=fit.horizontal
        val v=fit.vertical
        val dx=nx-x
        val dy=ny-y
        if(abs(dx)<h && abs(dy)<v)return
        if(abs(dx)/h>=abs(dy)/v){
            val count=(dx/h).toInt()
            repeat(abs(count).coerceAtMost(5)){emit(count.sign,0)}
            x+=count*h
            y=ny
        }else{
            val count=(dy/v).toInt()
            repeat(abs(count).coerceAtMost(3)){emit(0,count.sign)}
            y+=count*v
            x=nx
        }
    }
}

internal val alternates=mapOf(
    "." to ".,?!:;…'“”/—", "," to ",;:()[]{}<>", "₹" to "₹$€£¥₩₽¢",
    "a" to "aáàâäãåæā", "c" to "cçćč", "e" to "eéèêëēėę",
    "i" to "iíìîïī", "n" to "nñń", "o" to "oóòôöõøœō",
    "s" to "sśšß", "u" to "uúùûüū", "y" to "yýÿ", "z" to "zžźż"
)

internal data class GestureFit(val horizontal:Int=15,val vertical:Int=31,val extraMs:Long=0){
    companion object{
        fun from(profile:Profile?):GestureFit{
            val spread=profile?.spread?.values ?: return GestureFit()
            if(spread.size<10)return GestureFit()
            fun scale(value:Double)=if(value.isFinite()) ((value-.065)/.09).coerceIn(0.0,1.0) else 0.0
            val x=scale(spread.map{it.x}.average())
            val y=scale(spread.map{it.y}.average())
            return GestureFit(15+(7*x).roundToInt(),31+(10*y).roundToInt(),(140*max(x,y)).roundToLong())
        }
    }
}
