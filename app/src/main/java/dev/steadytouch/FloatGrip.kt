package dev.steadytouch

import android.content.Context
import android.graphics.Color
import android.view.*
import android.widget.*
import kotlin.math.roundToInt

/** Movement is confined to the IME window. Coordinates are layout preferences only. */
internal class FloatGrip(ctx:Context, private val host:View):TextView(ctx){
    private var startX=0f
    private var startY=0f
    private var originX=0
    private var originY=0
    private val params get()=host.layoutParams as LinearLayout.LayoutParams
    private val room get()=context.dp((resources.configuration.screenWidthDp-320).coerceIn(0,112))
    private val ceiling get()=context.dp((resources.configuration.screenHeightDp-275-
        context.keyboardFit.pitch*4-context.keyboardFit.lift).coerceIn(0,230))
    init{
        text="⠿   Move keyboard"
        gravity=Gravity.CENTER
        textSize=14f
    }
    fun configure(active:Boolean){
        visibility=if(active)VISIBLE else GONE
        setTextColor(Color.parseColor(context.silk.muted))
        if(active)place(context.dp(context.prefs.getInt("floatLeft",32)),context.dp(context.prefs.getInt("floatLift",66)))
        else {params.setMargins(0,0,0,0);host.requestLayout()}
    }
    private fun place(x:Int,y:Int){
        val left=x.coerceIn(0,room)
        params.setMargins(left,0,room-left,y.coerceIn(0,ceiling))
        host.requestLayout()
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                startX=e.rawX;startY=e.rawY
                originX=params.leftMargin
                originY=params.bottomMargin
            }
            MotionEvent.ACTION_MOVE->place(originX+(e.rawX-startX).roundToInt(),originY+(startY-e.rawY).roundToInt())
            MotionEvent.ACTION_CANCEL->place(originX,originY)
            MotionEvent.ACTION_UP->{
                val d=resources.displayMetrics.density
                context.prefs.edit().putInt("floatLeft",(params.leftMargin/d).roundToInt())
                    .putInt("floatLift",(params.bottomMargin/d).roundToInt()).apply()
            }
        }
        return true
    }
}
