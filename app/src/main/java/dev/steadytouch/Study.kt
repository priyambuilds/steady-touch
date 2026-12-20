package dev.steadytouch

import android.os.SystemClock
import android.text.InputType
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout

internal object Study {
    val passages=listOf(
        "we will arrive at noon.\nplease keep the door open.\nbring the blue book and coffee",
        "can you call me tonight.\nthe train was late.\nwe will meet outside the library",
        "kal milte hain.\ni will send the address.\nplease bring the tickets")
    val lines=listOf("meet me by the yellow door","bring coffee and a book","we will call after dinner",
        "the blue train leaves soon","please tell me the address","see you at the station",
        "kal milte hain","send the file to zoya","we need two green apples")+passages
    fun summary(target:String,actual:String,timeMs:Long):String{
        val seconds=timeMs.coerceAtLeast(1)/1000.0
        val errors=editDistance(target,actual)
        return "Character edits   $errors / ${target.length}\nTime   %.1f s\nSpeed   %.1f words/min".format(seconds,actual.length*12/seconds)
    }
}

/** No persistence, analytics, labels for learning, or access to another editor. */
internal fun LinearLayout.study(exit:()->Unit){
    val box=this
    val ctx=context
    val imm=ctx.getSystemService(InputMethodManager::class.java)
    val instructions=ctx.label("Use a fictional line. The selected keyboard processes your typing. Only continue if you agree. Results stay on this screen. Leave at any time to discard.",16,dim)
    put(instructions,top=14)
    var i=0
    val prompt=ctx.label(Study.lines[i],22,ink,true).apply{background=ctx.round("#D9EFFF",20);pad(14)}
    put(prompt,top=14)
    val field=EditText(ctx).apply{
        inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        isSaveEnabled=false
        importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        hint="Copy the line"; maxLines=3
        filters=arrayOf(android.text.InputFilter.LengthFilter(256))
        visibility=View.GONE
    }
    put(field,top=8)
    var start=0L
    val result=ctx.label("",18,ink,true).apply{accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE}
    put(result,top=8)
    val next=ctx.action("Next line"){}
    val startButton=ctx.action("Agree and start",true){}
    startButton.setOnClickListener{
        if(start==0L){
            next.isEnabled=false
            instructions.visibility=View.GONE
            result.text=""
            field.visibility=View.VISIBLE
            field.requestFocus()
            imm.showSoftInput(field,InputMethodManager.SHOW_IMPLICIT)
            start=SystemClock.elapsedRealtime()
            startButton.text="Finish line"
        }else if(field.text.isNotBlank()){
            val time=SystemClock.elapsedRealtime()-start
            result.text=Study.summary(Study.lines[i],field.text.toString(),time)
            imm.hideSoftInputFromWindow(field.windowToken,0)
            field.clearFocus();field.text.clear();field.visibility=View.GONE
            start=0L
            startButton.text="Try again"
            next.isEnabled=true
        }
    }
    next.setOnClickListener{
        i=(i+1)%Study.lines.size
        prompt.text=Study.lines[i]
        result.text=""
        startButton.text="Start line"
    }
    box.put(startButton,top=12)
    box.put(next,top=8)
    box.put(ctx.action("Discard and leave"){field.text.clear();exit()},top=8)
}
