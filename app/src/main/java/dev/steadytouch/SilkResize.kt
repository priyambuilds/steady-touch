package dev.steadytouch

import android.content.Context
import android.graphics.*
import android.graphics.drawable.InsetDrawable
import android.view.*
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import android.widget.*
import dev.steadytouch.KeyboardFit.Handle

internal fun Context.silkButton(icon:Int, name:String, primary:Boolean=false, action:()->Unit) =
    icon(icon, silk.key, name, action).apply {
        setColorFilter(Color.parseColor(if(primary) ink else silk.text))
        background=InsetDrawable(round(if(primary) silk.accent else silk.key,32),dp(4))
        pad(13)
    }

/** Only the live key grid determines the window height, even for a long scrolling palette. */
internal class SilkHost(ctx:Context):FrameLayout(ctx){
    override fun onMeasure(widthSpec:Int,heightSpec:Int){
        val content=getChildAt(0)
        measureChild(content,widthSpec,heightSpec)
        val height=resolveSize(content.measuredHeight+paddingBottom,heightSpec)
        super.onMeasure(widthSpec,MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY))
    }
}

internal fun FrameLayout.positionBoard(board:Board,fit:KeyboardFit){
    board.resize(fit.pitch)
    setPadding(0,0,0,context.dp(fit.lift))
    isClickable=true
}

/** Uses the same real, non-interactive keyboard underneath in both the app and IME. */
internal class SilkResize(
    ctx:Context, private val host:FrameLayout, private val board:Board,
    private val cancel:()->Unit, private val finish:()->Unit
):FrameLayout(ctx) {
    private val limits=ctx.fitLimits
    private var fit=ctx.keyboardFit
    private val color=ctx.silk.accent
    private val compact=limits.default<49
    private var owner:View?=null
    private val hint=ctx.label("Drag the edges to resize",14,white,true).apply {
        pad(12,0)
        gravity=Gravity.CENTER
        importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    init {
        isClickable=true
        background=ctx.round(if(ctx.silk==SilkStyle.DUSK)"#99121620" else "#B8121620",26).apply{setStroke(ctx.dp(2),Color.parseColor(this@SilkResize.color))}
        addView(handle(Handle.TOP),LayoutParams(-1,ctx.dp(48),Gravity.TOP))
        addView(handle(Handle.BOTTOM),LayoutParams(-1,ctx.dp(48),Gravity.BOTTOM))
        addView(ctx.silkButton(R.drawable.silk_x_regular,"Cancel resize"){cancel()},
            LayoutParams(ctx.dp(48),ctx.dp(48),Gravity.END or Gravity.TOP).apply{rightMargin=ctx.dp(7);topMargin=ctx.dp(4)})
        val center=ctx.stack(true).apply {
            gravity=Gravity.CENTER
            fun pill(text:String,res:Int,save:Boolean,click:()->Unit)=ctx.action(text,false,click).apply{
                setTextColor(Color.parseColor(if(save)ink else white))
                background=ctx.round(if(save)color else "#454A59",30)
                pad(14,0)
                minWidth=0
                maxLines=1
                setAutoSizeTextTypeUniformWithConfiguration(11,16,1,android.util.TypedValue.COMPLEX_UNIT_SP)
                val icon=ctx.getDrawable(res)!!.mutate().apply{
                    setTint(currentTextColor)
                    setBounds(0,0,ctx.dp(19),ctx.dp(19))
                }
                setCompoundDrawablesRelative(icon,null,null,null)
            }
            val w=ctx.dp(if(resources.configuration.screenWidthDp<360)92 else 106)
            addView(pill("Reset",R.drawable.silk_arrow_counter_clockwise_regular,false){applyFit(limits.fit())},w,ctx.dp(48))
            addView(handle(Handle.MOVE),LinearLayout.LayoutParams(ctx.dp(55),ctx.dp(55)).apply{
                marginStart=ctx.dp(10);marginEnd=ctx.dp(10)
            })
            addView(pill("Done",R.drawable.silk_check_bold,true){ctx.saveFit(fit);finish()},w,ctx.dp(48))
        }
        addView(center,LayoutParams(-1,-2,Gravity.CENTER))
        if(!compact){
            hint.setTextColor(Color.WHITE)
            hint.maxLines=1
            hint.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP)
            addView(hint,LayoutParams(-2,ctx.dp(30),Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply{
                topMargin=ctx.dp(27)
                leftMargin=ctx.dp(54);rightMargin=ctx.dp(54)
            })
        }
        arrive(0,0,.96f,200)
    }

    private fun applyFit(next:KeyboardFit){
        if(next==fit)return
        fit=next
        host.positionBoard(board,fit)
    }

    private fun handle(which:Handle):View {
        val ctx=context
        val move=which==Handle.MOVE
        val button=if(move) ctx.icon(R.drawable.silk_arrows_out_line_vertical_bold,"#171A24","Move keyboard").apply{
            setColorFilter(Color.WHITE)
            pad(14)
        } else ImageView(ctx).apply {
            val grip=ctx.round(color,8).apply{setSize(ctx.dp(68),ctx.dp(6))}
            setImageDrawable(grip)
            scaleType=ImageView.ScaleType.CENTER
            if(which==Handle.TOP)setPadding(0,0,0,ctx.dp(16))
            else setPadding(0,ctx.dp(23),0,0)
            contentDescription=if(which==Handle.TOP)"Top edge" else "Bottom edge"
        }
        var start=fit
        var raw=0f
        var pointer=-1
        var dragged=false
        val step=-12f
        fun nudge(delta:Float){applyFit(fit.drag(which,delta,limits))}
        button.isFocusable=true
        button.setOnClickListener{nudge(step)}
        // Also usable without a precise drag, including with switch access.
        button.accessibilityDelegate=object:View.AccessibilityDelegate(){
            override fun onInitializeAccessibilityNodeInfo(host:View, info:android.view.accessibility.AccessibilityNodeInfo){
                super.onInitializeAccessibilityNodeInfo(host,info)
                info.addAction(AccessibilityAction(AccessibilityAction.ACTION_CLICK.id,if(move)"Raise" else if(which==Handle.TOP)"Grow" else "Shrink"))
                info.addAction(AccessibilityAction(AccessibilityAction.ACTION_SCROLL_BACKWARD.id,if(move)"Lower" else if(which==Handle.TOP)"Shrink" else "Grow"))
                info.stateDescriptionCompat("Row height ${fit.pitch}, raised ${fit.lift}")
            }
            override fun performAccessibilityAction(host:View,action:Int,args:android.os.Bundle?):Boolean{
                if(action==AccessibilityAction.ACTION_SCROLL_BACKWARD.id){nudge(-step);return true}
                return super.performAccessibilityAction(host,action,args)
            }
        }
        button.setOnTouchListener{v,e->
            when(e.actionMasked){
                MotionEvent.ACTION_DOWN->{
                    if(owner!=null)return@setOnTouchListener false
                    owner=v
                    pointer=e.getPointerId(0)
                    v.parent.requestDisallowInterceptTouchEvent(true)
                    start=fit
                    raw=e.rawY
                    dragged=false
                    hint.text=if(move)"Move up or down" else "Drag the edges to resize"
                }
                MotionEvent.ACTION_MOVE,MotionEvent.ACTION_UP->{
                    if(owner!==v || pointer!=e.getPointerId(0))return@setOnTouchListener true
                    val delta=(e.rawY-raw)/resources.displayMetrics.density
                    if(kotlin.math.abs(delta)>4)dragged=true
                    if(dragged)applyFit(start.drag(which,delta,limits))
                    if(e.actionMasked==MotionEvent.ACTION_UP){
                        owner=null
                        if(!dragged)v.performClick()
                    }
                }
                MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_POINTER_DOWN->{
                    if(owner===v){applyFit(start);owner=null}
                }
            }
            true
        }
        return button
    }
    private fun android.view.accessibility.AccessibilityNodeInfo.stateDescriptionCompat(value:String){
        if(android.os.Build.VERSION.SDK_INT>=30)stateDescription=value
    }
}
