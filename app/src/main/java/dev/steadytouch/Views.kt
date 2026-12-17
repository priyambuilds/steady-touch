package dev.steadytouch

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.*
import android.view.*
import android.widget.*

const val ink = "#14203B"
const val blue = "#344CC5"
const val dim = "#52617A"
const val light = "#E6EBFF"
const val white = "#FFFFFF"
const val teal = "#086C57"
fun Context.dp(v: Int) = (resources.displayMetrics.density*v).toInt()
fun Context.round(color: String, radius: Int = 16) = GradientDrawable().apply {
    setColor(Color.parseColor(color)); cornerRadius = dp(radius).toFloat()
}
fun Context.stack(horizontal: Boolean = false) = LinearLayout(this).apply {
    orientation = if (horizontal) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
    gravity = Gravity.CENTER_VERTICAL
}
fun View.pad(x: Int, y: Int = x) = setPadding(context.dp(x),context.dp(y),context.dp(x),context.dp(y))
fun LinearLayout.put(v: View, height: Int = -2, weight: Float = 0f, top: Int = 0) {
    addView(v, LinearLayout.LayoutParams(if (weight>0) 0 else -1, if (height<0) height else context.dp(height), weight)
        .apply { topMargin = context.dp(top) })
}
fun Context.label(s: String, size: Int = 16, color: String = ink, bold: Boolean = false) =
    TextView(this).apply {
        text = s; textSize = size.toFloat(); setTextColor(Color.parseColor(color))
        if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
fun Context.action(s: String, primary: Boolean = false, click: () -> Unit) = Button(this).apply {
    text = s; isAllCaps = false; textSize = 16f
    minHeight = dp(50); pad(10,6)
    setTextColor(Color.parseColor(if (primary) white else blue))
    background = RippleDrawable(android.content.res.ColorStateList.valueOf(0x25000000),
        round(if (primary) blue else light,14),null)
    stateListAnimator = null
    setOnClickListener { click() }
}
