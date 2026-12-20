package dev.steadytouch

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.drawable.*
import android.view.*
import android.view.animation.*
import android.widget.*
import kotlin.math.*

internal const val pink="#FFB7D3"
internal const val yellow="#FFDE77"
internal const val sky="#97DAFF"
internal const val coral="#FF8976"
internal val spring=PathInterpolator(.19f,1.14f,.28f,1f)
internal fun View.arrive(offset:Int=18,delay:Long=0,scale:Float=.98f,duration:Long=390){
    if(!motionAllowed)return
    alpha=0f; translationY=context.dp(offset).toFloat(); scaleX=scale;scaleY=scale
    animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setStartDelay(delay)
        .setDuration(duration).setInterpolator(spring).start()
}
internal fun Context.wash(a:String,b:String,r:Int=26)=GradientDrawable(
    GradientDrawable.Orientation.TL_BR,intArrayOf(Color.parseColor(a),Color.parseColor(b))
).apply{ cornerRadius=dp(r).toFloat() }
internal fun Context.title(s:String,size:Int=34)=label(s,size,ink,true).apply{
    letterSpacing=-.045f;includeFontPadding=false
    setLineSpacing(0f,.96f)
    if(android.os.Build.VERSION.SDK_INT>=28)isAccessibilityHeading=true
}
internal fun Context.icon(res:Int,bg:String,desc:String?=null,click:(()->Unit)?=null)=ImageButton(this).apply{
    setImageResource(res);setColorFilter(Color.parseColor(ink))
    background=round(bg,if(desc==null)16 else 32)
    contentDescription=desc;pad(10);scaleType=ImageView.ScaleType.FIT_CENTER
    isFocusable=click!=null;isClickable=click!=null
    if(click!=null)setOnClickListener{click()}
    else importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
}
internal fun Context.wordmark()=stack(true).apply{
    gravity=Gravity.CENTER
    addView(icon(R.drawable.silk_waveform_bold,"#00000000").apply{pad(0)},dp(29),dp(29))
    addView(title(" SteadyTouch",20))
}
internal fun Context.link(text:String,click:()->Unit)=action(text,false,click).apply{
    background=round("#00000000");setTextColor(Color.parseColor(dim));minHeight=dp(48)
}
internal fun LinearLayout.menuItem(res:Int,color:String,name:String,detail:String="",click:()->Unit){
    val ctx=context
    put(ctx.stack(true).apply{
        pad(0,12);minimumHeight=ctx.dp(70)
        background=ctx.getDrawable(android.R.drawable.list_selector_background)
        addView(ctx.icon(res,color),ctx.dp(43),ctx.dp(43))
        put(ctx.stack().apply{
            pad(13,0)
            put(ctx.label(name,17,ink,true))
            if(detail.isNotEmpty())put(ctx.label(detail,14,dim),top=3)
        },weight=1f)
        addView(ctx.label("›",26,dim).apply{importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO})
        isFocusable=true;setOnClickListener{click()}
    })
    put(View(ctx).apply{setBackgroundColor(0xffedeef1.toInt())},1)
}
internal fun Context.progressPills(step:Int)=stack(true).apply{
    val colors=listOf(yellow,coral,sky,pink,yellow)
    listOf("Hello","Watch","Try","Setup","Ready").forEachIndexed{i,name->
        val current=step==i
        val pill=label(if(current)name else "",12,white,true).apply{
            gravity=Gravity.CENTER;includeFontPadding=false
            background=round(if(current)ink else if(i<step)colors[i] else "#EBECEF",20)
            if(current){contentDescription="Step ${i+1} of 5, $name";arrive(0,0,.78f)}
        }
        put(pill,if(current)26 else 10,if(current)1.45f else 1f)
        if(i<4)addView(Space(this@progressPills),dp(5),1)
    }
}
internal fun Context.info(header:String,copy:String,color:String="#F4F5F8")=stack().apply{
    background=round(color,22);pad(17)
    put(label(header,17,ink,true))
    put(label(copy,16,dim),top=6)
}
internal enum class Illustration { HELLO, REPAIR, TOUCH, SUN, SUCCESS, DOODLE }

/** Original vector artwork, animated only on screen entry. */
internal class KeyArt(ctx:Context,private val kind:Illustration):View(ctx){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER}
    private var time=1f
    private var clock:ValueAnimator?=null
    private val cap=PathInterpolator(.22f,1.32f,.36f,1f)
    private val faces=listOf("#FFFDF5","#FFE35C","#9EDBFF","#FFB4CD","#FFFEF7").map(Color::parseColor)
    private val edges=listOf("#DCC5B7","#E4A22E","#5395CD","#E37598","#D6BDAF").map(Color::parseColor)
    private val capPaints=faces.map{LinearGradient(-40f,-40f,40f,25f,it or 0x00202020,it,Shader.TileMode.CLAMP)}
    private val petal=RadialGradient(-9f,-83f,55f,Color.WHITE,0xffffdcbe.toInt(),Shader.TileMode.CLAMP)
    private val sun=RadialGradient(-19f,-30f,93f,0xfffff396.toInt(),0xffff9f15.toInt(),Shader.TileMode.CLAMP)
    private val medium=Typeface.create("sans-serif-medium",Typeface.NORMAL)
    private val spark=Path()
    private val xs=floatArrayOf(63f,155f,248f,120f,215f)
    private val ys=floatArrayOf(88f,52f,83f,171f,175f)
    private val angles=floatArrayOf(-14f,9f,18f,11f,-14f)
    init { importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onAttachedToWindow(){
        super.onAttachedToWindow()
        if(!motionAllowed){time=1f;return}
        time=0f
        clock=ValueAnimator.ofFloat(0f,1f).apply{
            duration=when(kind){Illustration.SUCCESS->1250L;Illustration.REPAIR->2900L;else->940L}
            interpolator=LinearInterpolator()
            addUpdateListener{time=it.animatedValue as Float;invalidate()}
            start()
        }
    }
    override fun onDetachedFromWindow(){clock?.cancel();clock=null;super.onDetachedFromWindow()}
    private fun Canvas.dot(x:Float,y:Float,r:Float,color:Int){p.color=color;drawCircle(x,y,r,p)}
    private fun Canvas.star(x:Float,y:Float,size:Float){
        p.color=Color.WHITE
        val path=spark.apply{rewind();moveTo(x,y-size);quadTo(x,y,x+size,y);quadTo(x,y,x,y+size);quadTo(x,y,x-size,y);quadTo(x,y,x,y-size)}
        drawPath(path,p)
    }
    override fun onDraw(c:Canvas){
        val fit=min(width/340f,height/236f)
        c.save();c.translate(width/2f,height/2f);c.scale(fit,fit);c.translate(-170f,-118f)
        val progress=cap.getInterpolation(min(1f,time*1.28f))
        val black=0xff191820.toInt()
        when(kind){
            Illustration.HELLO,Illustration.REPAIR,Illustration.TOUCH->{
                val word=if(kind==Illustration.TOUCH)"touch" else "hello"
                // REPAIR lands two neighbouring-key slips, then flips each cap to the intended letter.
                val repair=kind==Illustration.REPAIR
                val entry=if(repair)min(1f,time*2900f/940f) else time
                c.star(309f,154f,16f);c.star(60f,24f,10f)
                c.dot(32f,168f,5f,Color.WHITE);c.dot(292f,35f,4f,Color.WHITE)
                for(i in word.indices){
                    val k=cap.getInterpolation(((entry-i*.078f)/.68f).coerceIn(0f,1f))
                    val slip=if(repair)when(i){1->'r';4->'p';else->null} else null
                    val at=if(i==1).52f else .64f
                    val turn=if(slip==null)1f else ((time-at)/.11f).coerceIn(0f,1f)
                    val wrong=slip!=null && turn<.5f
                    val wobble=if(slip!=null && time in .36f..at)sin((time-.36f)*90f)*5f else 0f
                    c.save()
                    c.translate(xs[i]+(1-k)*32,ys[i]-(1-k)*96)
                    c.rotate(angles[i]+(1-k)*28+wobble)
                    c.scale(.58f+.42f*k,.58f+.42f*k)
                    if(slip!=null && turn>0f && turn<1f){
                        val flip=if(turn<.5f)1-turn*2 else cap.getInterpolation((turn-.5f)*2)
                        c.scale(max(.04f,flip),1f)
                    }
                    p.color=0x128c4832
                    for(j in 0..5)c.drawRoundRect(-41f-j, -26f,41f+j,51f+j,21f,21f,p)
                    p.color=if(wrong)0xffd9d7dd.toInt() else edges[i];c.drawRoundRect(-41f,-35f,41f,47f,20f,20f,p)
                    p.color=Color.WHITE;c.drawRoundRect(-41f,-42f,41f,40f,20f,20f,p)
                    if(!wrong){p.shader=capPaints[i]; c.drawRoundRect(-41f,-40f,41f,40f,20f,20f,p);p.shader=null}
                    else{p.color=0xfff4f3f6.toInt();c.drawRoundRect(-41f,-40f,41f,40f,20f,20f,p)}
                    p.color=if(wrong)0xffff6b55.toInt() else black;p.textSize=55f;p.typeface=medium
                    if(wrong)c.drawText(slip.toString(),0f,15f,p) else c.drawText(word,i,i+1,0f,15f,p)
                    c.restore()
                    if(slip!=null && turn>=1f && time-at-.11f<.2f){
                        val burst=((time-at-.11f)/.2f).coerceIn(0f,1f)
                        c.star(xs[i]+44f,ys[i]-40f-burst*14f,10f*(1-burst)+2f)
                    }
                }
            }
            Illustration.SUN,Illustration.DOODLE->{
                val flower=kind==Illustration.SUN
                c.translate(if(flower)280f else 172f,if(flower)156f else 119f)
                c.rotate(-12f+(1-progress)*28);c.scale(progress,progress)
                if(flower){
                    repeat(10){
                        p.shader=petal
                        c.drawCircle(0f,-69f,38f,p);p.shader=null;c.rotate(36f)
                    }
                    p.shader=sun
                    c.drawCircle(0f,0f,65f,p);p.shader=null
                }else{
                    c.star(-109f,-47f,22f);c.star(112f,18f,16f)
                    p.color=black;p.strokeWidth=8f;p.strokeCap=Paint.Cap.ROUND
                    c.drawLine(-42f,5f,-97f,-9f,p);c.drawLine(55f,4f,100f,-48f,p)
                    c.drawLine(-26f,57f,-57f,90f,p);c.drawLine(26f,57f,61f,93f,p)
                    c.dot(-102f,-9f,13f,black);c.dot(101f,-50f,14f,black)
                    c.drawRoundRect(-60f,-58f,76f,75f,30f,30f,p)
                    p.color=0xff509ffa.toInt();c.drawRoundRect(-58f,-53f,71f,70f,27f,27f,p)
                    p.color=black;c.drawRoundRect(-68f,-68f,64f,62f,29f,29f,p)
                    p.color=0xfffffdf6.toInt();c.drawRoundRect(-63f,-63f,59f,57f,25f,25f,p)
                }
                p.color=black
                for(x in listOf(-22f,22f))c.drawOval(x-6,-19f,x+6,3f,p)
                p.style=Paint.Style.STROKE;p.strokeWidth=5f;p.strokeCap=Paint.Cap.ROUND
                c.drawArc(-22f,-10f,22f,29f,22f,136f,false,p);p.style=Paint.Style.FILL
                p.color=0xffff8267.toInt(); for(x in listOf(-39f,39f))c.drawOval(x-9,4f,x+9,15f,p)
            }
            Illustration.SUCCESS->{
                val k=1-(1-time).pow(4)
                repeat(48){i->
                    val x=(i*89%337-168)*k; val y=(i*73%229-115)*k
                    c.save();c.translate(x+170,y+118-25*sin(time*Math.PI).toFloat());c.rotate(i*41f+time*270)
                    p.color=faces[i%5];c.drawRoundRect(-3f,-7f,3f,7f,2f,2f,p);c.restore()
                }
                c.translate(170f,118f);c.scale(progress,progress);c.dot(0f,0f,59f,Color.WHITE)
                p.color=black;p.strokeWidth=7f;p.strokeCap=Paint.Cap.ROUND
                val a=((time-.18f)*7).coerceIn(0f,1f)
                val b=((time-.32f)*5).coerceIn(0f,1f)
                if(a>0)c.drawLine(-24f,0f,-24+16*a,16*a,p)
                if(b>0)c.drawLine(-8f,16f,-8+33*b,16-33*b,p)
            }
        }
        c.restore()
    }
}

/** Only the app-owned preview gets spans. Never decorate a host editor's text. */
internal fun TextView.showPracticeText(value:String,corrected:Boolean){
    if(text.toString()==value)return
    val start=if(corrected)text.commonPrefixWith(value).length else value.length
    text=value
    if(start>=value.length || !motionAllowed)return
    val shown=android.text.SpannableString(value)
    val marker=android.text.style.BackgroundColorSpan(0xffffe69b.toInt())
    shown.setSpan(marker,start,value.length,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    setText(shown,TextView.BufferType.SPANNABLE)
    postDelayed({(text as? android.text.Spannable)?.removeSpan(marker)},420)
}
