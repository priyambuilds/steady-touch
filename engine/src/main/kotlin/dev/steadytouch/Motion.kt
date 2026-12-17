package dev.steadytouch

import kotlin.math.*

/** All timestamps use elapsed realtime in nanoseconds, independent of touch uptime. */
class MotionWindow {
    private data class Reading(val ns: Long, val x: Double, val y: Double, val z: Double)
    private val samples = ArrayDeque<Reading>()

    fun clear() = samples.clear()

    fun add(ns: Long, x: Double, y: Double, z: Double) {
        if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return
        samples.lastOrNull()?.let {
            if (ns <= it.ns) return
            if (ns - it.ns > 120_000_000L) clear()
        }
        samples.addLast(Reading(ns,x,y,z))
        while (samples.size > 48 || ns - samples.first().ns > 400_000_000L) samples.removeFirst()
    }

    // Remove constant gravity for acceleration. Angular velocity includes steady rotation.
    fun risk(now: Long, rotation: Boolean): Double? {
        if (samples.size < 6 || now - samples.last().ns !in 0..120_000_000L ||
            samples.last().ns - samples.first().ns < 160_000_000L) return null
        val n = samples.size
        val x = if (rotation) 0.0 else samples.sumOf { it.x } / n
        val y = if (rotation) 0.0 else samples.sumOf { it.y } / n
        val z = if (rotation) 0.0 else samples.sumOf { it.z } / n
        val rms = sqrt(samples.sumOf { (it.x-x).pow(2) + (it.y-y).pow(2) + (it.z-z).pow(2) } / n)
        // Experimental engineering bounds in rad/s or m/s². No medical interpretation.
        return (if (rotation) (rms-.18)/.82 else (rms-.55)/2.45).coerceIn(0.0,1.0)
    }
}
