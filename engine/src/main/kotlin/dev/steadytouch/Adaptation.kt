package dev.steadytouch

import kotlin.math.*

/** Bounded sufficient statistics. No samples, event times, or ordered history. */
data class Adjustment(
    val shift: Point = Point(0.0, 0.0),
    val caution: Double = 0.0,
    val repeatScale: Double = 1.0
)

data class Learning(val keys: Map<Char, Adjustment> = emptyMap(), val updates: Int = 0) {
    operator fun get(key: Char) = keys[key] ?: Adjustment()
}

sealed interface Feedback {
    val raw: Char
    data class Aim(override val raw: Char, val proposed: Char, val position: Point) : Feedback
    data class Repeat(override val raw: Char, val gap: Long) : Feedback
}

fun Profile.offset(key: Char): Point = (offsets[key] ?: bias) + learning[key].shift

/** Only called on an explicit choice for the current, still-reversible action. */
fun Profile.learn(event: Feedback, accepted: Boolean): Profile {
    val key = event.raw
    if (key !in centers) return this
    val updated = learning.keys.toMutableMap()
    val prior = learning[key]
    when (event) {
        is Feedback.Aim -> {
            val intended = if (accepted) event.proposed else key
            val origin = centers[intended] ?: return this
            val residual = event.position - origin - offset(intended)
            if (!residual.squared.isFinite() || residual.squared > 1.6) return this
            // A rejection increases the evidence needed to replace this raw key.
            val caution = if (accepted) prior.caution * .75 else min(.65, prior.caution + .34)
            updated[key] = prior.copy(caution = caution)
            val target = updated[intended] ?: Adjustment()
            val next = target.shift + residual * .09
            val bounded = next * min(1.0, .12 / max(.001, sqrt(next.squared)))
            updated[intended] = target.copy(shift = bounded)
        }
        is Feedback.Repeat -> {
            if (window == 0L || event.gap !in 0..160) return this
            // Never expand past calibration. Protect a restored interval even at max strength.
            val scale = if (accepted) prior.repeatScale + .1 * (1 - prior.repeatScale)
                        else min(prior.repeatScale * .8, event.gap / (1.3 * window))
            updated[key] = prior.copy(repeatScale = scale)
        }
    }
    return copy(learning = Learning(updated, (learning.updates + 1).coerceAtMost(1_000_000)))
}
