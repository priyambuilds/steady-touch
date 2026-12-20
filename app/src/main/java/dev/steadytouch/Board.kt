package dev.steadytouch

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.*
import android.widget.*

class Board(ctx: Context, private val practice: Boolean = false,
            private val editor: Boolean = false,
            private val send: (String,Tap?) -> Unit): LinearLayout(ctx) {
    var onContact:(()->Unit)?=null
    val touching get()=fingers.isNotEmpty()
    private val keys = mutableMapOf<SilkKey,String>()
    private val bubble = SilkPreview(this)
    private val faces = mutableMapOf<Int,SilkKey>()
    private var labelSize=ctx.legend
    private var style=ctx.silk
    internal var previews=ctx.flag("previews",true)
    private var cursorGesture=ctx.flag("cursorGesture",true)
    private var caps=false
    private var lastShift=-1000L
    internal var onPalette:((String)->Unit)?=null
    internal var onMove:((Int,Int,Boolean)->Unit)?=null
    internal var canRepeat:()->Boolean={false}
    internal var actionLabel=""
        set(value){field=value;paintKeys()}
    private var spacing=ctx.prefs.getInt("spacing",0).coerceIn(-1,1)
    private val d=resources.displayMetrics.density
    private val brush=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER}
    private var holdPointer=-1
    private var consumed=-1
    internal var gestureFit=GestureFit()
    private var track:TrackMotion?=null
    private var holdKey=""
    private var lastX=0f
    private var lastY=0f
    private var repeats=0
    private var alternatives=""
    private val repeatDelete=object:Runnable{
        override fun run(){
            if(consumed<0 || holdKey!="⌫" || literal || !canRepeat() || repeats>=12)return
            send("⌫",null)
            repeats++
            postDelayed(this,if(repeats<3)230L else 145L)
        }
    }
    private val hold=Runnable{
        val finger=fingers[holdPointer]
        if(finger!=null && !finger.moving && !finger.multi && !literal && hasWindowFocusOrIme()){
            when(holdKey){
                "space" -> track=TrackMotion(lastX/d,lastY/d,gestureFit)
                "⌫" -> if(!canRepeat())return@Runnable
                else -> alternatives=alternates[holdKey]?.let{if(upper)it.uppercase() else it} ?: return@Runnable
            }
            consumed=holdPointer
            bubble.clear()
            if(context.flag("haptic",true))performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            if(holdKey=="⌫") {
                repeats=0
                repeatDelete.run()
            }
            invalidate()
        }
    }
    private fun hasWindowFocusOrIme()=isAttachedToWindow && isShown && windowVisibility==VISIBLE
    private fun stopHold(){
        removeCallbacks(hold)
        removeCallbacks(repeatDelete)
        if(track!=null || alternatives.isNotEmpty())invalidate()
        track=null
        holdPointer=-1
        consumed=-1
        holdKey=""
        alternatives=""
    }
    private fun startHold(id:Int,x:Float,y:Float){
        stopHold()
        if(!editor || literal)return
        val key=keys[faces[id]] ?: return
        val delay=when{
            key=="space" && cursorGesture -> 490L
            key=="⌫" && context.flag("holdDelete",true) -> 650L
            key in alternates && (!context.flag("dwell") || context.flag("light")) && context.flag("longKeys",true) -> 560L
            else -> return
        }
        holdPointer=id
        lastX=x;lastY=y
        holdKey=key
        postDelayed(hold,delay+gestureFit.extraMs)
    }
    override fun dispatchDraw(c:Canvas){
        if(track==null && alternatives.isEmpty()){super.dispatchDraw(c);return}
        val mid=width/2f
        val cy=height/2f
        brush.color=Color.parseColor(style.key)
        c.drawRoundRect(9*d,4*d,width-9*d,height-5*d,24*d,24*d,brush)
        brush.color=Color.parseColor(style.text)
        brush.textSize=20*d
        c.drawText(if(track!=null)"Precision mode" else alternatives,mid,cy-6*d,brush)
        brush.textSize=14*d
        c.drawText(if(track!=null)"Slide to move  ·  Lift to finish" else "Lift, then tap a character",mid,cy+22*d,brush)
        if(track!=null){
            brush.color=Color.parseColor(style.accent)
            c.drawCircle(lastX,lastY,9*d,brush)
            brush.alpha=60
            c.drawCircle(lastX,lastY,24*d,brush)
        }
    }
    internal fun autoShift(on:Boolean){
        if(!editor || literal || caps || symbols || upper==on)return
        upper=on
        lastShift=-1000L
        paintKeys()
    }
    internal fun setSpacing(value:Int){spacing=value.coerceIn(-1,1);paintKeys()}
    internal fun dock(){
        val side=if(context is android.app.Activity)0 else context.prefs.getInt("dock",0)
        val inset=if(resources.configuration.screenWidthDp>=375)context.dp(52) else 0
        setPadding(if(side==1)inset else 0,0,if(side == -1)inset else 0,paddingBottom)
    }
    private val span get()=(width-paddingLeft-paddingRight).coerceAtLeast(1)
    private fun normalizedX(x:Float)=(x-paddingLeft)*10.0/span
    internal fun refreshAppearance(){
        dock()
        spacing=context.prefs.getInt("spacing",0).coerceIn(-1,1)
        style=context.silk
        previews=context.flag("previews",true)
        cursorGesture=context.flag("cursorGesture",true)
        setBackgroundColor(Color.parseColor(style.base))
        resize(context.pitch,context.legend)
        paintKeys()
    }
    fun resetContact(){
        stopHold()
        bubble.clear()
        keys.keys.forEach { it.clearPress() }
        faces.clear()
        fingers.clear()
        path.clear()
    }
    override fun onDetachedFromWindow(){ resetContact();super.onDetachedFromWindow() }
    override fun onWindowFocusChanged(hasWindowFocus:Boolean){
        if(!hasWindowFocus)resetContact()
        super.onWindowFocusChanged(hasWindowFocus)
    }
    fun resize(pitch:Int,size:Int=labelSize){
        if(touching)return
        resetContact()
        val labelsChanged=labelSize!=size
        labelSize=size
        requestedHeight=context.dp(context.fitLimits.fit(pitch).pitch)
        keyHeight=requestedHeight
        for(i in 0 until childCount)getChildAt(i).layoutParams.height=keyHeight
        requestLayout()
        if(labelsChanged)paintKeys()
    }
    private val fingers = mutableMapOf<Int,Finger>()
    private data class Finger(val start: Point, val down: Long, var sum: Point = start,
                              var count: Int = 1, var multi: Boolean = false, var scrub:Int=0, var moving:Boolean=false,val path:PathFeatures=PathFeatures(start,down))
    private var upper = false
    private var fieldLayout=FieldLayout()
    private var pad=false
    private var symbols = false
    private var more = false
    private var requestedHeight=ctx.dp(ctx.pitch)
    private var keyHeight = requestedHeight
    override fun onMeasure(widthMeasureSpec:Int,heightMeasureSpec:Int){
        val size=MeasureSpec.getSize(heightMeasureSpec)
        val available=if(MeasureSpec.getMode(heightMeasureSpec)==MeasureSpec.UNSPECIFIED || childCount==0)
            requestedHeight else ((size-paddingBottom-paddingTop)/childCount).coerceAtLeast(1)
        val height=minOf(requestedHeight,available)
        if(height!=keyHeight){
            keyHeight=height
            for(i in 0 until childCount)getChildAt(i).layoutParams.height=height
        }
        super.onMeasure(widthMeasureSpec,heightMeasureSpec)
    }
    var target: Char? = null
        set(value) { field = value; paintKeys() }
    var posture:()->Int={0}
    var capturePath=false
    private val path=mutableListOf<Point>()
    fun practicePath()=path.toList()
    var literal = ctx.flag("private")
        set(value){
            if(field==value)return
            field=value
            if(editor)rebuild() else resetContact()
        }
    var ignored = false
    init {
        orientation = VERTICAL
        setBackgroundColor(Color.parseColor(style.base))
        if(!editor)setPadding(0,0,0,ctx.dp(ctx.keyboardFit.lift))
        dock()
        rebuild()
    }
    private fun rebuild() {
        resetContact()
        removeAllViews()
        keys.clear()
        if(pad){
            fieldLayout.pad.forEach{line->makeRow(line.map{it to 1f})}
            paintKeys()
            return
        }
        val letters = when {
            !symbols -> rows
            more -> FieldLayout.more
            else -> FieldLayout.symbols
        }
        letters.forEachIndexed { i, row ->
            val items = row.map { it.toString() to 1f }.toMutableList()
            if (i == 1) { items.add(0,"" to .5f); items.add("" to .5f) }
            if (i == 2) {
                items.add(0,(if(symbols) "More" else "⇧") to 1.5f)
                items.add("⌫" to 1.5f)
            }
            makeRow(items)
        }
        if (!practice && symbols && more) makeRow(listOf("ABC" to 1.7f, "←" to 1.6f,
            "→" to 1.6f, "space" to 3.5f, "↵" to 1.6f))
        else if (!practice) makeRow(listOf((if(symbols)"ABC" else "?123") to 1.55f,
            (if(fieldLayout.pad.isNotEmpty())"123" else if(editor && !literal)"Emoji" else "Switch") to 1.12f, (if(symbols)"," else fieldLayout.quick) to .92f,
            "space" to 3.8f, "." to .92f, "↵" to 1.69f))
        paintKeys()
    }
    private fun makeRow(items: List<Pair<String,Float>>) {
        val row = context.stack(true)
        addView(row,LayoutParams(-1,keyHeight))
        for ((key,weight) in items) {
            if (key.isEmpty()) { row.put(Space(context),-1,weight); continue }
            val b = SilkKey(context,key)
            b.setOnClickListener { activate(key,null) }
            b.contentDescription = when(key) {
                "⌫" -> "Backspace"
                "⇧" -> "Shift"
                "↵" -> "Enter"
                "?123" -> "Numbers and symbols"
                "ABC" -> "Letters"
                "123" -> "Digit keypad"
                "More" -> if(more)"First symbols page" else "More symbols"
                "space" -> "Space"
                "Switch" -> "Switch keyboard"
                "←" -> "Move cursor left"
                "→" -> "Move cursor right"
                else -> key
            }
            if(editor && !literal && key in alternates)b.setOnLongClickListener{
                if(literal || !context.flag("longKeys",true))false else {
                    val options=alternates.getValue(key)
                    onPalette?.invoke(if(upper)options.uppercase() else options)
                    true
                }
            }
            keys[b] = key
            row.put(b,-1,weight)
        }
    }
    private fun paintKeys() {
        keys.forEach { (b,key) ->
            val active = key == target?.toString() || (key == "⇧" && upper) || key == "↵"
            b.bind(upper && !symbols, active && key!="↵",labelSize,style,caps,spacing,actionLabel)
        }
    }
    internal fun configure(layout:FieldLayout,legacy:Boolean){
        fieldLayout=layout
        pad=layout.pad.isNotEmpty()
        symbols=legacy
        more=false
        rebuild()
    }
    private fun activate(key: String, tap: Tap?) {
        if (practice && key.first() !in centers && key!="⌫") return
        when(key) {
            "⇧" -> {
                val now=android.os.SystemClock.uptimeMillis()
                caps=editor && upper && !caps && now-lastShift<=380
                upper=caps || !upper
                lastShift=now
                paintKeys()
                send("shift",null)
            }
            "?123","ABC","More","123" -> {
                when{
                    pad -> {pad=false;symbols=false}
                    key=="More" -> more=!more
                    key=="123" -> pad=true
                    else -> { symbols=!symbols;more=false }
                }
                upper = false; caps=false; rebuild(); send("layout",null)
            }
            else -> {
                send(if (upper && key.length==1) key.uppercase() else key,tap)
                if (upper && !caps && key.length==1) { upper=false; paintKeys() }
            }
        }
    }
    private fun hit(p: Point): SilkKey? {
        val x = p.x * span / 10
        val y = p.y * keyHeight
        return keys.keys.firstOrNull {
            val row = it.parent as View
            x>=it.left && x<it.right && y>=row.top && y<row.bottom
        }
    }
    /** Scripted press for the onboarding demo. Only a disabled board plays it, so it never types. */
    internal fun showPress(ch:Char,down:Boolean){
        if(isEnabled)return
        val code=when(ch){' '->"space";'\n'->"↵";'?','!'->".";else->ch.lowercaseChar().toString()}
        val key=keys.entries.firstOrNull{it.value==code}?.key ?: return
        val now=SystemClock.uptimeMillis()
        if(down){key.press(DEMO,now,motionAllowed);bubble.down(DEMO,key,now,motionAllowed)}
        else{key.releasePointer(DEMO,now);bubble.up(DEMO,now)}
    }
    private val DEMO=91
    override fun onInterceptTouchEvent(ev: MotionEvent) = true
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if(!isEnabled)return true
        fun point(i: Int) = Point(normalizedX(e.getX(i)),e.getY(i).toDouble()/keyHeight)
        val i = e.actionIndex
        val id = e.getPointerId(i)
        fun feedback(j:Int) {
            val pointer=e.getPointerId(j)
            val key=hit(point(j))
            if(faces[pointer]===key)return
            val now=android.os.SystemClock.uptimeMillis()
            faces.remove(pointer)?.releasePointer(pointer,now)
            if(key!=null){
                faces[pointer]=key
                key.press(pointer,now,motionAllowed)
            }
            bubble.down(pointer,key,now,motionAllowed)
        }
        fun scrub(j:Int):Boolean {
            val f=fingers[e.getPointerId(j)] ?: return false
            if(!editor || !cursorGesture || literal || f.multi || keys[hit(f.start)]!="space")return f.moving
            val dx=(point(j).x-f.start.x)*span/10
            val dy=(point(j).y-f.start.y)*keyHeight
            // Deliberate horizontal travel only. Small excursions remain ordinary space taps.
            val slop=context.dp(11+gestureFit.horizontal)
            if(!f.moving && (kotlin.math.abs(dx)<slop || kotlin.math.abs(dx)<2*kotlin.math.abs(dy)))return false
            val step=context.dp(1+gestureFit.horizontal)
            val next=if(!f.moving) (if(dx>0)1 else -1) else
                f.scrub + ((dx-f.scrub*step)/step).toInt()
            repeat(kotlin.math.abs(next-f.scrub).coerceAtMost(12)){
                send(if(next>f.scrub)"→" else "←",null)
            }
            f.moving=true
            f.scrub=next
            return true
        }
        fun collect(j:Int) {
            val finger=fingers[e.getPointerId(j)] ?: return
            fun record(p:Point,time:Long,pressure:Float,size:Float) {
                if(capturePath) {
                    if(path.size>=96) path.removeAt(1)
                    path+=p
                }
                finger.sum+=p; finger.count++
                finger.path.add(p,time,pressure.toDouble(),size.toDouble())
            }
            for(h in 0 until e.historySize) record(
                Point(normalizedX(e.getHistoricalX(j,h)),e.getHistoricalY(j,h).toDouble()/keyHeight),
                e.getHistoricalEventTime(h),e.getHistoricalPressure(j,h),e.getHistoricalSize(j,h))
            record(point(j),e.eventTime,e.getPressure(j),e.getSize(j))
        }
        when(e.actionMasked) {
            MotionEvent.ACTION_CANCEL -> resetContact()
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                onContact?.invoke()
                if(e.actionMasked==MotionEvent.ACTION_DOWN) fingers.clear()
                if(capturePath) { path.clear(); path+=point(i) }
                fingers[id] = Finger(point(i),e.eventTime)
                if(fingers.size>1) fingers.values.forEach { it.multi=true }
                feedback(i)
                if(fingers.size==1)startHold(id,e.x,e.y) else {
                    removeCallbacks(hold)
                    removeCallbacks(repeatDelete)
                }
            }
            MotionEvent.ACTION_MOVE -> for(j in 0 until e.pointerCount) {
                val pointer=e.getPointerId(j)
                if(pointer==consumed){
                    lastX=e.getX(j);lastY=e.getY(j)
                    track?.move(lastX/d,lastY/d){x,y->onMove?.invoke(x,y,false)}
                    if(holdKey=="⌫" && keys[hit(point(j))]!="⌫") removeCallbacks(repeatDelete)
                    invalidate()
                    continue
                }
                if(consumed>=0)continue
                if(pointer==holdPointer && (keys[hit(point(j))]!=holdKey ||
                        kotlin.math.abs(e.getX(j)-lastX)>18*d || kotlin.math.abs(e.getY(j)-lastY)>18*d))removeCallbacks(hold)
                collect(j)
                if(!scrub(j) && fingers.containsKey(e.getPointerId(j)))feedback(j)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val now=android.os.SystemClock.uptimeMillis()
                faces.remove(id)?.releasePointer(id,now)
                bubble.up(id,now)
                if(consumed>=0){
                    if(id==consumed){
                        val palette=alternatives
                        resetContact()
                        if(palette.isNotEmpty())onPalette?.invoke(palette)
                    }else fingers.remove(id)
                    return true
                }
                if(id==holdPointer)stopHold()
                collect(i)
                val moved=scrub(i)
                val f = fingers.remove(id) ?: return true
                if(moved)return true
                val end = point(i)
                val key = keys[hit(end)] ?: return true
                if (!practice && !literal && context.flag("dwell") && !context.flag("light") && e.eventTime-f.down<200 && key.first() in centers) return true
                ignored=false
                val data = if (key.length==1 && key.first() in centers)
                    Tap(key.first(), f.down, e.eventTime, listOf(f.start,end,f.sum*(1.0/f.count)), f.multi,f.path.result(),posture())
                else null
                activate(key,data)
                if(!ignored && editor && !literal && context.flag("sound"))playSoundEffect(SoundEffectConstants.CLICK)
                if(!ignored && context.flag("haptic",true)) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        }
        return true
    }
}
