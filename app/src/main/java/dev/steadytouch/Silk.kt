package dev.steadytouch

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.Button
import kotlin.math.*

internal val Context.fitLimits get() = KeyboardFit.Limits.forWindow(resources.configuration.screenHeightDp)
private val Context.suffix get() = if(resources.configuration.screenHeightDp<480) "Compact" else ""
internal val Context.keyboardFit get() = fitLimits.fit(
    prefs.getInt("keyPitch$suffix", if(suffix.isEmpty() && flag("large")) 69 else fitLimits.default),
    prefs.getInt("keyLift$suffix", 0))
internal fun Context.saveFit(fit:KeyboardFit) {
    prefs.edit().putInt("keyPitch$suffix",fit.pitch).putInt("keyLift$suffix",fit.lift).apply()
}
internal val Context.pitch get() = keyboardFit.pitch
internal val Context.legend get() = prefs.getInt("legend",21).coerceIn(16,29)

internal enum class SilkStyle(val title:String, val base:String, val key:String, val special:String,
                             val text:String, val muted:String, val accent:String, val depth:String) {
    DUSK("Dusk","#1C1D24","#33343E","#292A33","#F9F9FF","#DDDFEC","#9DDAFF","#101116"),
    PEACH("Peach","#F5EAE4","#FFFDFC","#EAD8CF","#241D1A","#544037","#FFA286","#BFA79D"),
    BUTTER("Butter","#FFF0C1","#FFFDF3","#FFE099","#302412","#473715","#FFCB47","#DABB73"),
    OCEAN("Ocean","#0C2238","#1B3A56","#132F49","#FAFCFF","#D1E7FA","#66DEFC","#04111F"),
    CHERRY("Cherry","#F8E2E6","#FFF9FB","#EFC8D0","#34161E","#50262F","#FF879E","#D6A4AF"),
    MONO("Mono","#030303","#282828","#191919","#FFFFFF","#FFFFFF","#FFFFFF","#585858"),
    DAY("Day","#DEE6F0","#FFFFFF","#C8D4E3","#141C27","#2D3D52","#8DCEFF","#A2B1C3")
}
internal val Context.silk get() = if(flag("contrast"))SilkStyle.MONO else SilkStyle.values().getOrNull(prefs.getInt("silkStyle",0)) ?: SilkStyle.DUSK
internal val View.motionAllowed get()=ValueAnimator.areAnimatorsEnabled() && !context.flag("reduce")
private val release=PathInterpolator(.16f,1.35f,.34f,1f)
private val lift=PathInterpolator(.15f,.74f,.28f,1f)
private val ease=PathInterpolator(0f,0f,.58f,1f)
private val transfer=PathInterpolator(.16f,.75f,.34f,1f)
private val blend=ArgbEvaluator()
private val pressedInk=0xff494949.toInt()

/** Only the drawn surface moves. Button bounds are also the decoder's hit cells. */
internal class SilkKey(ctx:Context,val code:String):Button(ctx) {
    private val d=resources.displayMetrics.density
    private val brush=Paint(Paint.ANTI_ALIAS_FLAG)
    private val command=code in listOf("Emoji","Switch","⇧","⌫","↵","?123","ABC","More","←","→")
    val printable=!command && code.length==1
    private val radius=d*when(code){"↵"->18;"space"->14;else->if(command) 14 else 10}
    private var icon:Drawable?=null
    private var gap=0
    private var depth=0
    private var idle=0
    private var fg=0
    private var down=0L
    private var up=0L
    private var active=false
    private var animateFace=false
    private val pressedBy=mutableSetOf<Int>()
    init {
        stateListAnimator=null; elevation=0f; background=null
        minHeight=0; minimumHeight=0; minWidth=0; minimumWidth=0; pad(0)
        gravity=android.view.Gravity.CENTER
        isAllCaps=false; maxLines=1; setHorizontallyScrolling(false)
        isSaveEnabled=false
    }
    fun bind(upper:Boolean,highlight:Boolean,size:Int,style:SilkStyle,caps:Boolean,spacing:Int,actionLabel:String) {
        gap=spacing
        val iconId=when(code){
            "⇧"->if(upper) R.drawable.silk_arrow_fat_up_fill else R.drawable.silk_arrow_fat_up_regular
            "⌫"->R.drawable.silk_backspace_bold
            "↵"->if(actionLabel.isEmpty())R.drawable.silk_arrow_elbow_down_left_bold else 0
            "Emoji"->R.drawable.silk_smiley_regular
            "Switch"->R.drawable.silk_keyboard_regular
            else->0
        }
        icon=if(iconId==0)null else context.getDrawable(iconId)?.mutate()
        text=if(upper&&code.length==1) code.uppercase() else code
        if(code=="↵"){
            contentDescription=actionLabel.ifEmpty{"Enter"}
            if(actionLabel.isNotEmpty())text=actionLabel
        }
        // Keep the actual character for accessibility and use Silk capitals on the key face.
        isAllCaps=!context.flag("liveCase") && printable && code.first() in 'a'..'z'
        typeface=Typeface.create("sans-serif",Typeface.NORMAL)
        if(printable)contentDescription=text
        if(code=="⇧"){isSelected=upper;contentDescription=if(caps)"Caps lock" else if(upper)"Shift on" else "Shift"}
        val maxSize=if(printable)size-2 else 15
        setAutoSizeTextTypeUniformWithConfiguration(11,maxSize,1,android.util.TypedValue.COMPLEX_UNIT_SP)
        depth=Color.parseColor(style.depth)
        idle=Color.parseColor(when{
            highlight->if(caps)coral else yellow
            code=="↵"->style.accent
            command->style.special
            else->style.key
        })
        fg=Color.parseColor(when{
            highlight || code=="↵"->ink
            command || code=="space"->style.muted
            else->style.text
        })
        setTextColor(fg)
        invalidate()
    }
    override fun onInitializeAccessibilityNodeInfo(info:android.view.accessibility.AccessibilityNodeInfo){
        super.onInitializeAccessibilityNodeInfo(info)
        // TextView otherwise publishes the all-caps decoration as the character to be typed.
        if(printable)info.text=text
        if(android.os.Build.VERSION.SDK_INT>=29)info.isTextEntryKey=printable || code=="space"
    }
    fun press(id:Int,time:Long,animate:Boolean){
        pressedBy.add(id); down=time;active=true;animateFace=animate;invalidate()
    }
    fun releasePointer(id:Int,time:Long){
        if(pressedBy.remove(id)&&pressedBy.isEmpty()){
            up=max(time,down+34);invalidate()
        }
    }
    fun clearPress(){pressedBy.clear();active=false;invalidate()}
    override fun onDraw(c:Canvas){
        val elapsed=if(pressedBy.isNotEmpty()) 0f else (SystemClock.uptimeMillis()-up).coerceAtLeast(0).toFloat()
        if(elapsed>=105)active=false
        val held=active||isPressed
        val t=if(active)elapsed else if(isPressed)0f else 105f
        val squeeze=if(held&&animateFace)1-release.getInterpolation(t/105f) else 0f
        val color=if(!held)idle else if(!animateFace)pressedInk else
            blend.evaluate(ease.getInterpolation(min(t/85,1f)),pressedInk,idle) as Int
        val dark=Color.luminance(color)<.36
        val tint=if(dark && Color.luminance(fg)<.36)Color.WHITE else fg
        if(currentTextColor!=tint)setTextColor(tint)
        c.save()
        c.translate(0f,2*d*squeeze)
        c.scale(1-.045f*squeeze,1-.05f*squeeze,width/2f,height/2f)
        val x=d*(2.5f+gap);val y=d*(3.5f+gap)
        brush.color=depth
        val edge=if(!held)1f else if(animateFace)ease.getInterpolation(min(t/75,1f)) else 0f
        c.drawRoundRect(x,y,width-x,height-y+edge*d*2f,radius,radius,brush)
        brush.color=color
        c.drawRoundRect(x,y,width-x,height-y,radius,radius,brush)
        if(icon!=null){
            val half=min(context.dp(12),min(width,height)/2-context.dp(5))
            icon!!.apply{setTint(tint);setBounds(width/2-half,height/2-half,width/2+half,height/2+half);draw(c)}
        }else super.onDraw(c)
        c.restore()
        if(active&&pressedBy.isEmpty())postInvalidateOnAnimation()
    }
}

/** One non-interactive drawable in the parent overlay, including room above row one. */
internal class SilkPreview(private val board:Board):Drawable(){
    private val d=board.resources.displayMetrics.density
    private val bg=Paint(Paint.ANTI_ALIAS_FLAG)
    private val type=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.WHITE;textSize=27*d;textAlign=Paint.Align.CENTER}
    private var host:View?=null
    private var owner=-1
    private var glyph=""
    private var start=0L
    private var end=Long.MAX_VALUE
    private var px=0f
    private var py=0f
    private var lastCol=0
    private var row=-1
    private var direction=0
    private var motion=false
    private var fresh=false
    fun down(id:Int,key:SilkKey?,now:Long,animate:Boolean){
        if(key==null||!key.printable||board.literal||!board.previews){clear();return}
        val h=board.parent as? View ?:return
        val parent=key.parent as View
        direction=if(owner>=0 && now<end && row==parent.top && abs(lastCol-key.left)<=key.width+2) (lastCol-key.left).sign else 0
        owner=id;row=parent.top;lastCol=key.left;glyph=key.text.toString().let{if(board.context.flag("liveCase"))it else it.uppercase()}
        start=now;end=Long.MAX_VALUE;motion=animate;fresh=true
        px=(board.left+parent.left+key.left+key.width/2f).coerceIn(24*d,h.width-24*d)
        py=max(3*d,board.top+parent.top-54*d)
        if(host!==h){host?.overlay?.remove(this);host=h;h.overlay.add(this)}
        setBounds(0,0,h.width,h.height)
        invalidateSelf()
    }
    fun up(id:Int,now:Long){if(owner==id){end=max(now,start+68)+if(motion)56 else 0;invalidateSelf()}}
    fun clear(){host?.overlay?.remove(this);host=null;owner=-1;glyph=""}
    override fun draw(c:Canvas){
        val now=SystemClock.uptimeMillis()
        if(owner<0)return
        if(now>=end&&!fresh){
            val stamp=start
            board.post{if(start==stamp && SystemClock.uptimeMillis()>=end)clear()}
            return
        }
        val elapsed=(now-start).coerceAtLeast(0).toFloat()
        val exit=if(!motion||fresh||end==Long.MAX_VALUE)0f else ease.getInterpolation(((now-end+56)/56f).coerceIn(0f,1f))
        fresh=false
        val apex=when{
            !motion||elapsed>=68->0f
            elapsed<32.64f->lift.getInterpolation(elapsed/32.64f)
            else->1-lift.getInterpolation((elapsed-32.64f)/35.36f)
        }
        val enter=if(motion&&elapsed<32.64f)1-apex else 0f
        val stretch=if(motion&&elapsed<64) .14f*(1-transfer.getInterpolation(elapsed/64)) else 0f
        val alpha=((1-exit)*255).toInt()
        c.save()
        c.translate(px,py+d*(4*(enter+exit)-1.5f*apex))
        c.scale(1-.04f*(enter+exit)+.02f*apex,1-.08f*enter-.1f*exit+.035f*apex,0f,52*d)
        c.save()
        c.scale(1+abs(direction)*stretch,1f,-direction*22*d,0f)
        bg.color=0x22000000;bg.alpha=alpha/8
        c.drawRoundRect(-22*d,2*d,22*d,55*d,15*d,15*d,bg)
        bg.color=pressedInk;bg.alpha=alpha
        c.drawRoundRect(-22*d,0f,22*d,52*d,15*d,15*d,bg)
        c.restore()
        type.alpha=alpha
        c.drawText(glyph,0f,26*d-(type.descent()+type.ascent())/2,type)
        c.restore()
        if(elapsed<68 || end!=Long.MAX_VALUE)invalidateSelf()
    }
    override fun setAlpha(alpha:Int){}
    override fun setColorFilter(filter:ColorFilter?){}
    @Deprecated("Required by Drawable") override fun getOpacity()=PixelFormat.TRANSLUCENT
}
