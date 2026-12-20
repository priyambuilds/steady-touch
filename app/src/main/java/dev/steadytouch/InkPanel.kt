package dev.steadytouch

import android.content.Context
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*

/** Explicit single-stroke modes. A candidate is never committed until tapped. */
internal object Strokes {
    private val digits=mapOf('0' to "40020407396987828040",'1' to "4049",'2' to "02408084390989",
        '3' to "00408244864909",'4' to "0006868089",'5' to "8000044475874909",
        '6' to "8004074987854404",'7' to "008029",'8' to "44020040824407898944",'9' to "8480400004448489")
    private val letters=mapOf(
        'A' to "0940896662",'B' to "09006072834575876809",'C' to "80400207094988",
        'D' to "09004084864909",'E' to "80000464040989",'F' to "090454040080",
        'G' to "804002070949898454",'H' to "000904848089",'I' to "4049",
        'J' to "8086693907",'K' to "000904808904",'L' to "000989",
        'M' to "0900458089",'N' to "09008980",'O' to "40020407396987828040",
        'P' to "090060826504",'Q' to "40020407396987828040024589",'R' to "09006082650489",
        'S' to "8040022475874908",'T' to "00804049",'U' to "000739698780",
        'V' to "004980",'W' to "0029456980",'X' to "0089448009",'Y' to "0045804549",
        'Z' to "00800989")
    private fun scale(points:List<Point>):List<Point>{
        val left=points.minOf{it.x};val top=points.minOf{it.y}
        val w=points.maxOf{it.x}-left;val h=points.maxOf{it.y}-top
        val size=max(w,h).coerceAtLeast(.001)
        return points.map{Point((it.x-left-w/2)/size,(it.y-top-h/2)/size)}
    }
    private fun sample(p:List<Point>):List<Point>{
        val distances=p.zipWithNext{a,b->sqrt((a-b).squared)}.runningFold(0.0,Double::plus)
        var i=1
        return List(24){j->
            val at=distances.last()*j/23
            while(i<distances.lastIndex && distances[i]<at)i++
            p[i-1]+(p[i]-p[i-1])*((at-distances[i-1])/max(.0001,distances[i]-distances[i-1]))
        }
    }
    private fun cost(a:List<Point>,b:List<Point>)=a.indices.sumOf{(a[it]-b[it]).squared}/a.size
    fun read(input:List<Point>,numeric:Boolean=false):List<String>{
        if(input.size<2)return emptyList()
        val points=sample(scale(input))
        val reverse=points.reversed()
        return (if(numeric)digits else letters).map{(ch,encoded)->
            val target=sample(scale(encoded.chunked(2).map{Point(it[0].digitToInt().toDouble(),it[1].digitToInt().toDouble())}))
            ch.toString() to min(cost(points,target),cost(reverse,target))
        }.sortedBy{it.second}.take(3).map{it.first}
    }
    fun glide(input:List<Point>,words:Sequence<String>):List<String>{
        if(input.size<2)return emptyList()
        val finger=sample(input)
        return words.mapNotNull{word->
            if(word.length !in 2..15 || word.any{it !in centers})return@mapNotNull null
            val start=(centers.getValue(word.first())-input.first()).squared
            val end=(centers.getValue(word.last())-input.last()).squared
            if(start>1.1 || end>1.1)return@mapNotNull null
            val path=sample(word.map{centers.getValue(it)})
            word to (cost(finger,path)+.4*(start+end))
        }.sortedBy{it.second}.map{it.first}.distinct().take(3).toList()
    }
}

internal class InkPanel(ctx:Context,private val glide:Boolean,private val insert:(String)->Unit):LinearLayout(ctx){
    private val palette=ctx.silk
    private val options=ctx.stack(true)
    private val surface=Pad(ctx)
    private var version=0
    private var mode=0
    private fun results(values:List<String>){
        options.removeAllViews()
        for(value in values)options.put(context.action(value){insert(value);clear()}.apply{
            background=context.round(palette.accent,24);setTextColor(Color.BLACK);pad(3)
        },46,1f)
        if(values.isEmpty())options.put(context.label(if(glide)"Glide a word" else if(mode==2)"Draw one digit" else "Draw one block letter",14,palette.text),46,2f)
        options.put(context.action("␣"){insert(" ")}.apply{contentDescription="Space";pad(0)},46,.8f)
        options.put(context.action("×"){clear()}.apply{contentDescription="Clear stroke";pad(0)},46,.8f)
    }
    private fun clear(){
        version++
        surface.points.clear()
        surface.invalidate()
        results(emptyList())
    }
    init{
        orientation=VERTICAL
        if(!glide)put(context.stack(true).apply{
            listOf("ABC","abc","123").forEachIndexed{i,label->
                put(context.action(label){mode=i;clear()}.apply{isAllCaps=false;pad(0)},48,1f)
            }
        })
        put(options,46)
        put(surface,if(ctx.pitch<49)94 else 155,top=6)
        results(emptyList())
    }
    private inner class Pad(ctx:Context):View(ctx){
        val points=mutableListOf<Point>()
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER}
        private val d=resources.displayMetrics.density
        init{
            background=ctx.round(palette.key,19)
            contentDescription=if(glide)"Glide across the letters" else "Draw one capital letter in one stroke"
        }
        override fun onDraw(canvas:Canvas){
            val w=width/10f;val h=if(glide)height/3f else w
            paint.color=Color.parseColor(palette.text)
            paint.textSize=18*d
            if(glide)centers.forEach{(ch,p)->canvas.drawText(ch.uppercase(),(p.x*w).toFloat(),(p.y*h).toFloat()+6*d,paint)}
            else if(points.isEmpty())canvas.drawText("One stroke · A–Z",width/2f,height/2f,paint)
            paint.color=Color.parseColor(if(palette==SilkStyle.DUSK)sky else "#2876B6")
            paint.strokeWidth=d*4
            paint.strokeCap=Paint.Cap.ROUND
            for(i in 1 until points.size){
                val a=points[i-1];val b=points[i]
                canvas.drawLine((a.x*w).toFloat(),(a.y*h).toFloat(),(b.x*w).toFloat(),(b.y*h).toFloat(),paint)
            }
        }
        override fun onTouchEvent(e:MotionEvent):Boolean{
            if(e.actionMasked==MotionEvent.ACTION_DOWN){
                parent.requestDisallowInterceptTouchEvent(true)
                clear()
            }
            if(e.actionMasked==MotionEvent.ACTION_CANCEL || e.pointerCount>1){clear();return true}
            if(points.size<256)points+=Point(e.x*10.0/width,if(glide)e.y*3.0/height else e.y*10.0/width)
            invalidate()
            if(e.actionMasked==MotionEvent.ACTION_UP && points.size>1){
                val stamp=++version
                val copy=points.toList()
                val kind=mode
                val assets=context.applicationContext.assets
                worker.execute{
                    val values=if(!glide)Strokes.read(copy,kind==2).map{if(kind==1)it.lowercase() else it} else runCatching{
                        assets.open("english.txt").bufferedReader().useLines{lines->
                            Strokes.glide(copy,Shortcuts.items.asSequence().flatMap{it.split(" ").asSequence()}+sequenceOf("hi","ok","me","we","he","do","be","my","at","on","am","in","go","by","it","no","to","of","is","or","as","us","kal","kya","hai","haan","nahi","milte","achha","kaise","aaj","yaar","theek","namaste","ghar","karo","chalo","baad","bahut")+lines.filterNot{it.startsWith("#")}.take(20000).map{it.substringBefore(' ')})
                        }
                    }.getOrDefault(emptyList())
                    post{if(isAttachedToWindow && version==stamp)results(values)}
                }
            }
            return true
        }
    }
    companion object{private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()}
}
