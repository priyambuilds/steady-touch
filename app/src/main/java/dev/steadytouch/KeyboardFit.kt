package dev.steadytouch

import kotlin.math.roundToInt

/** Dp above the system navigation area. Four rows always share one integral pitch. */
internal data class KeyboardFit(val pitch: Int, val lift: Int) {
    enum class Handle { TOP, BOTTOM, MOVE }
    data class Limits(val min: Int, val max: Int, val default: Int, val available: Int) {
        fun fit(pitch: Int = default, lift: Int = 0): KeyboardFit {
            val p = pitch.coerceIn(min, max)
            return KeyboardFit(p, lift.coerceIn(0, available - 4*p))
        }
        companion object {
            fun forWindow(height: Int) = if (height < 480)
                Limits(36, 44, 40, (height - 140).coerceIn(176, 216))
            else {
                val space = (height - 234).coerceIn(224, 400)
                Limits(49, minOf(75, space/4), 56, space)
            }
        }
    }

    // Always resolve from DOWN and absolute screen travel. The IME window itself moves during drag.
    fun drag(handle: Handle, dy: Float, limits: Limits): KeyboardFit {
        val rows = (dy/4).roundToInt()
        return when (handle) {
            Handle.TOP -> limits.fit(minOf(pitch - rows, (limits.available - lift)/4), lift)
            Handle.MOVE -> limits.fit(pitch, lift - dy.roundToInt())
            Handle.BOTTOM -> {
                val p = (pitch + rows).coerceIn(limits.min, minOf(limits.max, pitch + lift/4))
                KeyboardFit(p, lift + (pitch - p)*4)
            }
        }
    }
}
