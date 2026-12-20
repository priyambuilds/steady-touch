package dev.steadytouch

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import android.view.animation.PathInterpolator
import kotlin.math.*
import kotlin.random.Random

/**
 * Scripted onboarding animation, not decoder output. Each beat is the literal taps of an unsteady hand
 * and the draft shown once that beat is corrected. Typing never pauses for a correction. Words in braces
 * are drawn as still uncertain. All text is fictional.
 */
internal class DemoScene(val eyebrow:String,val title:String,val caption:String,
                         val beats:List<Pair<String,String>>,val badge:String?=null)

internal val demoScenes=listOf(
    DemoScene("LIVE SENTENCE REPAIR  ·  1 / 3","Fixes the whole sentence\nwhile you type.",
        "Extra taps, slips and repeats are cleaned up as you go.",listOf(
        "hhwy " to "hey ",
        "cccnn " to "hey {cnn} ",
        "wwe " to "hey can we ",
        "meeeet  " to "hey can we meet ",
        "st tthr " to "hey can we meet at the ",
        "cqqfe " to "hey can we meet at the {cqfe} ",
        "tomorrrpw??" to "Hey, can we meet at the cafe tomorrow?"
    )),
    DemoScene("PARAGRAPH MEMORY  ·  2 / 3","Remembers the\nwhole paragraph.",
        "A clue on the next line fixes a word you typed before it.",listOf(
        "pick upp rhe " to "pick up the ",
        "cske " to "pick up the {cske} ",
        "on tgee wayy." to "pick up the {cske} on the way.",
        "\nshe tirrns " to "Pick up the {cske} on the way.\nShe turns ",
        "sevvem, " to "Pick up the {cske} on the way.\nShe turns seven, ",
        "so gget " to "Pick up the {cske} on the way.\nShe turns seven, so get ",
        "cqqndles.." to "Pick up the cake on the way.\nShe turns seven, so get candles."
    )),
    DemoScene("ON-DEVICE AI  ·  3 / 3","Reads what\nyou meant.",
        "Even when almost every key is off, the sentence comes through. No internet needed.",listOf(
        "i tjjibk " to "i {tjibk} ",
        "wwe shoukkd " to "i think we should ",
        "kewwve eaelyy " to "i think we should leave early ",
        "bcss tjje " to "i think we should leave early {bcs} the ",
        "traaim gwtts " to "i think we should leave early because the train {gwts} ",
        "vwryy bissy.." to "I think we should leave early, because the train gets very busy."
    ),badge="On-device AI")
)

/**
 * The taps panel and practice pad of the demo. Key presses go to [press], which plays them on a real,
 * disabled [Board] so the keyboard is the one the app ships.
 */
internal class FlowDemo(ctx:Context,private val scene:DemoScene,private val press:(Char,Boolean)->Unit):View(ctx){
    private class Beat(val raw:String,val text:String,val unsure:List<IntRange>,
                       val changed:List<IntRange>,val earlier:List<IntRange>){
        var fix=0L
        val times=LongArray(raw.length)
    }
    private class Event(val time:Long,val ch:Char,val down:Boolean)
    private val d=resources.displayMetrics.density
    private val sp=resources.displayMetrics.scaledDensity
    private val beats:List<Beat>
    private val events:List<Event>
    private val total:Long
    private var origin=0L
    private var fired=0
    private val cap=PathInterpolator(.22f,1.32f,.36f,1f)
    private val lift=PathInterpolator(.15f,.74f,.28f,1f)
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val text=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.parseColor(ink);textSize=21*sp;typeface=Typeface.DEFAULT_BOLD}
    private val heading=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{textSize=14*sp;typeface=Typeface.DEFAULT_BOLD}
    private val taps=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{textSize=18*sp;typeface=Typeface.DEFAULT_BOLD;color=Color.parseColor(ink)}
    private val small=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{textSize=12*sp;typeface=Typeface.DEFAULT_BOLD}
    private val dotted=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        style=Paint.Style.STROKE;strokeWidth=2.4f*d;color=Color.parseColor(coral);strokeCap=Paint.Cap.ROUND
        pathEffect=DashPathEffect(floatArrayOf(.1f,5*d),0f)
    }
    private val arc=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeWidth=3f*d;strokeCap=Paint.Cap.ROUND}
    private val rect=RectF()
    private val path=Path()
    private val piece=Path()

    init{
        importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_YES
        val built=ArrayList<Beat>()
        var previous=""
        var doubtful=emptyList<IntRange>()
        for((raw,shown) in scene.beats){
            val (clean,unsure)=parse(shown)
            val changed=diff(previous+raw,clean)
            val resolved=changed.filter{r->r.first<previous.length && doubtful.any{it.first==r.first}}
            built+=Beat(raw,clean,unsure,changed,resolved)
            previous=clean
            doubtful=unsure
        }
        // Unsteady rhythm: quick bursts on repeated letters, uneven gaps between keys.
        val list=ArrayList<Event>()
        var t=500L
        built.forEachIndexed{b,beat->
            val r=Random(b*131+7)
            for(k in beat.raw.indices){
                val c=beat.raw[k]
                val repeat=k>0 && c==beat.raw[k-1]
                t+=when{repeat->38L+r.nextLong(34);c=='\n'->300L;c==' '->140L+r.nextLong(70);else->88L+r.nextLong(90)}
                beat.times[k]=t
                list+=Event(t,c,true);list+=Event(t+if(repeat)32L else 52L,c,false)
            }
            // The fix lands while the next word is already being typed.
            beat.fix=t+if(b==built.lastIndex)260L else 150L+r.nextLong(90)
        }
        beats=built
        events=list.sortedBy{it.time}
        total=built.last().fix
        contentDescription="Example. Taps: ${built.joinToString(""){it.raw}.replace('\n',' ')}. Becomes: ${built.last().text.replace('\n',' ')}"
    }
    private fun parse(s:String):Pair<String,List<IntRange>>{
        val out=StringBuilder();val ranges=ArrayList<IntRange>();var open=-1
        for(c in s)when(c){'{'->open=out.length;'}'->{ranges+=open until out.length;open=-1};else->out.append(c)}
        return out.toString() to ranges
    }
    /** Word ranges of b outside a longest common word sequence with a. */
    private fun diff(a:String,b:String):List<IntRange>{
        val wa=Regex("\\S+").findAll(a).map{it.value}.toList()
        val wb=Regex("\\S+").findAll(b).toList()
        val n=wa.size;val m=wb.size
        val l=Array(n+1){IntArray(m+1)}
        for(i in n-1 downTo 0)for(j in m-1 downTo 0)
            l[i][j]=if(wa[i]==wb[j].value)l[i+1][j+1]+1 else max(l[i+1][j],l[i][j+1])
        val keep=BooleanArray(m);var i=0;var j=0
        while(i<n&&j<m){
            if(wa[i]==wb[j].value){keep[j]=true;i++;j++} else if(l[i+1][j]>=l[i][j+1])i++ else j++
        }
        return wb.filterIndexed{k,_->!keep[k]}.map{it.range}
    }
    fun replay(){
        while(fired<events.size){val e=events[fired++];if(!e.down)press(e.ch,false)}
        fired=0;origin=SystemClock.uptimeMillis();invalidate()
    }
    override fun onAttachedToWindow(){super.onAttachedToWindow();replay()}
    override fun onDetachedFromWindow(){fired=events.size;super.onDetachedFromWindow()}
    private fun clock():Long=if(!motionAllowed)total+3000 else SystemClock.uptimeMillis()-origin

    override fun onDraw(c:Canvas){
        val t=clock()
        if(motionAllowed)while(fired<events.size && events[fired].time<=t){val e=events[fired++];press(e.ch,e.down)}
        val w=width.toFloat()
        // The newest correction so far, plus every tap typed after the beat it belongs to.
        val base=beats.indexOfLast{it.fix<=t}
        val prefix=if(base<0)"" else beats[base].text
        val pending=StringBuilder()
        for(j in base+1 until beats.size)for(k in beats[j].raw.indices)if(beats[j].times[k]<=t)pending.append(beats[j].raw[k])
        val shown=prefix+pending
        val unsure=if(base<0)emptyList() else beats[base].unsure
        val done=base==beats.lastIndex

        // Literal taps, styled like the walkthrough's sample panel.
        val tapsBottom=60*d
        paint.color=Color.parseColor("#FFE7A1")
        rect.set(0f,0f,w,tapsBottom);c.drawRoundRect(rect,24*d,24*d,paint)
        heading.color=Color.parseColor(ink);c.drawText("Your taps",18*d,24*d,heading)
        var right=w-18*d
        scene.badge?.let{badge->
            val bw=small.measureText(badge)+22*d
            rect.set(w-14*d-bw,14*d,w-14*d,40*d)
            paint.color=Color.parseColor(ink);c.drawRoundRect(rect,20*d,20*d,paint)
            small.color=Color.WHITE;c.drawText(badge,rect.left+11*d,rect.centerY()+4.3f*d,small)
            right=rect.left-10*d
        }
        val typed=StringBuilder()
        for(beat in beats)for(k in beat.raw.indices)if(beat.times[k]<=t)typed.append(beat.raw[k])
        var line=typed.toString().replace("\n","  ")
        while(line.isNotEmpty() && taps.measureText(line)>right-18*d)line=line.drop(1)
        taps.alpha=150;c.drawText(line.dropLast(1),18*d,49*d,taps)
        taps.alpha=255;if(line.isNotEmpty())c.drawText(line.takeLast(1),18*d+taps.measureText(line.dropLast(1)),49*d,taps)

        // The practice pad.
        val top=tapsBottom+10*d
        val bottom=height.toFloat()
        paint.color=Color.WHITE
        rect.set(0f,top,w,bottom);c.drawRoundRect(rect,20*d,20*d,paint)
        paint.style=Paint.Style.STROKE;paint.strokeWidth=2*d;paint.color=0xffd6dae2.toInt()
        rect.inset(d,d);c.drawRoundRect(rect,19*d,19*d,paint);paint.style=Paint.Style.FILL
        heading.color=Color.parseColor(dim);c.drawText("With SteadyTouch",16*d,top+28*d,heading)

        val left=16*d
        val textTop=top+44*d
        val layout=StaticLayout.Builder.obtain(shown,0,shown.length,text,(w-32*d).toInt()).setLineSpacing(3*d,1f).build()
        val shift=max(0f,layout.height-(bottom-textTop-12*d))
        c.save()
        c.clipRect(0f,top+34*d,w,bottom-4*d)
        c.translate(left,textTop-shift)
        val caretLine=layout.getLineForOffset(shown.length)
        // The yellow practice-pad marker pops onto each fix, then fades as typing continues.
        if(base>=0){
            val age=t-beats[base].fix
            val keep=if(done)2200f else 700f
            paint.color=0xffffe69b.toInt()
            paint.alpha=(255*(1-((age-keep)/600f).coerceIn(0f,1f))).toInt()
            val pop=if(motionAllowed).72f+.28f*cap.getInterpolation((age/320f).coerceIn(0f,1f)) else 1f
            if(paint.alpha>0)for(r in beats[base].changed)chip(c,layout,r,pop)
            paint.alpha=255
        }
        // A later clue reaching back to a word that was still uncertain, drawn under the text.
        if(base>=0 && t-beats[base].fix<2400)for(r in beats[base].earlier){
            val age=t-beats[base].fix
            val k=(age/820f).coerceIn(0f,1f)
            val fade=1-((age-1600)/800f).coerceIn(0f,1f)
            val tl=layout.getLineForOffset(r.first)
            val tx=(layout.getPrimaryHorizontal(r.first)+layout.getPrimaryHorizontal(r.last+1))/2
            val ty=layout.getLineTop(tl)+4*d
            val sx=layout.getPrimaryHorizontal(shown.length).coerceAtMost(w-left*2)
            val sy=layout.getLineTop(caretLine)+4*d
            val cy=max(-(textTop-shift)+top+40*d,min(sy,ty)-34*d)
            path.rewind();path.moveTo(sx,sy)
            path.quadTo((sx+tx)/2,cy,tx,ty)
            val m=PathMeasure(path,false)
            val reach=m.length*lift.getInterpolation(k)
            piece.rewind();m.getSegment(0f,reach,piece,true)
            arc.color=Color.parseColor(coral);arc.alpha=(200*fade).toInt();c.drawPath(piece,arc)
            val pos=FloatArray(2);m.getPosTan(reach,pos,null)
            paint.color=Color.parseColor(coral);paint.alpha=(255*fade).toInt()
            c.drawCircle(pos[0],pos[1],(3+2*cap.getInterpolation(k))*d,paint);paint.alpha=255
        }
        layout.draw(c)
        for(r in unsure)if(r.last<shown.length){
            val ln=layout.getLineForOffset(r.first)
            val y=layout.getLineBaseline(ln)+5*d
            c.drawLine(layout.getPrimaryHorizontal(r.first),y,layout.getPrimaryHorizontal(r.last+1),y,dotted)
        }
        val cx=layout.getPrimaryHorizontal(shown.length)+2*d
        if(!done||(t/530)%2==0L){
            paint.color=Color.parseColor(ink)
            c.drawRect(cx,layout.getLineTop(caretLine)+3*d,cx+2*d,layout.getLineBottom(caretLine).toFloat()-2*d,paint)
        }
        c.restore()

        if(motionAllowed && t<total+3000)postInvalidateOnAnimation()
    }
    private fun chip(c:Canvas,layout:StaticLayout,r:IntRange,scale:Float){
        if(r.last>=layout.text.length)return
        val a=layout.getLineForOffset(r.first);val z=layout.getLineForOffset(r.last)
        for(ln in a..z){
            val x0=if(ln==a)layout.getPrimaryHorizontal(r.first) else layout.getLineLeft(ln)
            val x1=if(ln==z)layout.getPrimaryHorizontal(r.last+1) else layout.getLineRight(ln)
            rect.set(x0-4*d,layout.getLineTop(ln)+d,x1+4*d,layout.getLineBottom(ln)-d)
            c.save();c.scale(scale,scale,rect.centerX(),rect.centerY())
            c.drawRoundRect(rect,9*d,9*d,paint);c.restore()
        }
    }
}
