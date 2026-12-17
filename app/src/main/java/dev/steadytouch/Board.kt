package dev.steadytouch

import android.content.Context
import android.graphics.Color
import android.view.*
import android.widget.*

class Board(ctx: Context, private val practice: Boolean = false,
            private val send: (String,Tap?) -> Unit): LinearLayout(ctx) {
    private val keys = mutableMapOf<Button,String>()
    private val fingers = mutableMapOf<Int,Finger>()
    private data class Finger(val start: Point, val down: Long, var sum: Point = start,
                              var count: Int = 1, var multi: Boolean = false,val path:PathFeatures=PathFeatures(start,down))
    private var upper = false
    private var symbols = false
    private var more = false
    private val keyHeight = ctx.dp(if(resources.configuration.screenHeightDp < 480) 40 else if(ctx.flag("large")) 69 else 56)
    var target: Char? = null
        set(value) { field = value; paintKeys() }
    var posture:()->Int={0}
    var capturePath=false
    private val path=mutableListOf<Point>()
    fun practicePath()=path.toList()
    var literal = false
    var ignored = false
    init {
        orientation = VERTICAL
        setBackgroundColor(Color.parseColor("#E1E6F0"))
        rebuild()
    }
    private fun rebuild() {
        removeAllViews()
        keys.clear()
        val letters = when {
            !symbols -> rows
            more -> listOf("~`|•√π÷×¶∆","£€₹^°={}\\","%©®™✓<>")
            else -> listOf("1234567890","@#₹_&-+()","!?/:;'\"")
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
        if (!practice) makeRow(listOf((if(symbols)"ABC" else "?123") to 1.7f, "," to 1f,
            "Switch" to 1.6f, "space" to 3.1f, "." to 1f, "↵" to 1.6f))
        paintKeys()
    }
    private fun makeRow(items: List<Pair<String,Float>>) {
        val row = context.stack(true)
        addView(row,LayoutParams(-1,keyHeight))
        for ((key,weight) in items) {
            if (key.isEmpty()) { row.put(Space(context),-1,weight); continue }
            val b = context.action(key) { activate(key,null) }
            b.pad(0)
            b.minimumWidth = 0
            b.textSize = if(key.length==1) 21f else 13f
            b.contentDescription = when(key) {
                "⌫" -> "Backspace"
                "⇧" -> "Shift"
                "↵" -> "Enter"
                else -> key
            }
            b.setSingleLine()
            keys[b] = key
            row.put(b,-1,weight)
        }
    }
    private fun paintKeys() {
        keys.forEach { (b,key) ->
            val active = key == target?.toString() || (key == "⇧" && upper) || key == "↵"
            val special = key.length>1 && key!="space" || key in listOf("⌫","⇧")
            b.text = if (upper && !symbols && key.length==1) key.uppercase() else key
            b.background = android.graphics.drawable.InsetDrawable(context.round(
                if (active) blue else if(special) "#CBD4E6" else white,9),context.dp(2),context.dp(3),context.dp(2),context.dp(3))
            b.setTextColor(Color.parseColor(if(active) white else ink))
        }
    }
    fun numeric() { symbols = true; rebuild() }
    private fun activate(key: String, tap: Tap?) {
        if (practice && key.first() !in centers && key!="⌫") return
        when(key) {
            "⇧" -> { upper = !upper; paintKeys(); send("shift",null) }
            "?123","ABC","More" -> {
                if (key=="More") more = !more else { symbols = !symbols; more = false }
                upper = false; rebuild(); send("layout",null)
            }
            else -> {
                send(if (upper && key.length==1) key.uppercase() else key,tap)
                if (upper && key.length==1) { upper=false; paintKeys() }
            }
        }
    }
    private fun hit(p: Point): Button? {
        val x = p.x * width / 10
        val y = p.y * keyHeight
        return keys.keys.firstOrNull {
            val row = it.parent as View
            x>=it.left && x<it.right && y>=row.top && y<row.bottom
        }
    }
    override fun onInterceptTouchEvent(ev: MotionEvent) = true
    override fun onTouchEvent(e: MotionEvent): Boolean {
        fun point(i: Int) = Point(e.getX(i)*10.0/width,e.getY(i).toDouble()/keyHeight)
        val i = e.actionIndex
        val id = e.getPointerId(i)
        keys.keys.forEach { it.alpha=1f }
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
                Point(e.getHistoricalX(j,h)*10.0/width,e.getHistoricalY(j,h).toDouble()/keyHeight),
                e.getHistoricalEventTime(h),e.getHistoricalPressure(j,h),e.getHistoricalSize(j,h))
            record(point(j),e.eventTime,e.getPressure(j),e.getSize(j))
        }
        when(e.actionMasked) {
            MotionEvent.ACTION_CANCEL -> fingers.clear()
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if(e.actionMasked==MotionEvent.ACTION_DOWN) fingers.clear()
                if(capturePath) { path.clear(); path+=point(i) }
                fingers[id] = Finger(point(i),e.eventTime)
                if(fingers.size>1) fingers.values.forEach { it.multi=true }
                hit(point(i))?.alpha=.55f
            }
            MotionEvent.ACTION_MOVE -> for(j in 0 until e.pointerCount) {
                collect(j)
                hit(point(j))?.alpha=.55f
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                collect(i)
                val f = fingers.remove(id) ?: return true
                val end = point(i)
                val key = keys[hit(end)] ?: return true
                if (!practice && !literal && context.flag("dwell") && e.eventTime-f.down<200 && key.first() in centers) return true
                ignored=false
                val data = if (key.length==1 && key.first() in centers)
                    Tap(key.first(), f.down, e.eventTime, listOf(f.start,end,f.sum*(1.0/f.count)), f.multi,f.path.result(),posture())
                else null
                activate(key,data)
                if(!ignored && context.flag("haptic",true)) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        }
        return true
    }
}
