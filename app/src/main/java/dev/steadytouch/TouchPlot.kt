package dev.steadytouch

import android.content.Context
import android.graphics.*
import android.view.View

/** Practice-only visualization. Coordinates are normalized to the same pitch as Board. */
class TouchPlot(ctx:Context,val profile:Profile):View(ctx) {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val trails=mutableListOf<List<Point>>()
    private val shades=mutableListOf<String>()
    var shown=0
        set(value) { field=value; invalidate() }
    fun add(path:List<Point>,color:String) {
        trails+=path; shades+=color
        shown=trails.size
    }
    fun pop() { trails.removeAt(trails.lastIndex); shades.removeAt(shades.lastIndex) }
    fun reset() { trails.clear(); shades.clear(); shown=0 }
    override fun onDraw(c:Canvas) {
        val w=width/10f
        val h=height/3f
        paint.textAlign=Paint.Align.CENTER
        paint.textSize=w*.44f
        paint.typeface=Typeface.DEFAULT_BOLD
        for((k,center) in centers) {
            val x=center.x.toFloat()*w
            val y=center.y.toFloat()*h
            paint.color=Color.parseColor("#EDF1FB")
            c.drawRoundRect(x-w*.47f,y-h*.46f,x+w*.47f,y+h*.46f,w*.14f,w*.14f,paint)
            paint.color=Color.parseColor(dim)
            c.drawText(k.uppercase(),x,y+w*.12f,paint)
            val offset=profile.offset(k)
            paint.color=Color.parseColor("#834354BF")
            c.drawCircle(x+offset.x.toFloat()*w,y+offset.y.toFloat()*h,w*.052f,paint)
        }
        for(i in 0 until minOf(shown,trails.size)) {
            val trace=trails[i]
            val point=trace.lastOrNull() ?: continue
            paint.color=Color.parseColor(shades[i])
            paint.alpha=if(i==shown-1) 245 else 135
            paint.strokeWidth=w*.09f
            for(j in 1 until trace.size) {
                val a=trace[j-1]; val b=trace[j]
                c.drawLine(a.x.toFloat()*w,a.y.toFloat()*h,b.x.toFloat()*w,b.y.toFloat()*h,paint)
            }
            val x=point.x.toFloat()*w; val y=point.y.toFloat()*h
            c.drawCircle(x,y,w*.14f,paint)
            if(i==shown-1) {
                paint.style=Paint.Style.STROKE
                paint.strokeWidth=w*.05f
                c.drawCircle(x,y,w*.26f,paint)
                paint.style=Paint.Style.FILL
            }
        }
    }
}
