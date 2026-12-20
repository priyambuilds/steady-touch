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

    // Compare motion around the actual finger-down interval. Sensor times
    // use elapsedRealtimeNanos. Caller converts Android input uptime.
    fun during(start:Long,end:Long,rotation:Boolean):Double? {
        if(end<start || end-start>1_000_000_000L) return null
        val points=samples.filter { it.ns in start-35_000_000L..end+10_000_000L }
        if(points.size<2 || end-points.last().ns>65_000_000L) return null
        val energy=if(rotation) points.map { sqrt(it.x*it.x+it.y*it.y+it.z*it.z) }.average()/.95
            else points.zipWithNext { a,b ->
                sqrt((a.x-b.x).pow(2)+(a.y-b.y).pow(2)+(a.z-b.z).pow(2))
            }.average()/2.5
        return energy.coerceIn(0.0,1.0)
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

/** Conservative fusion. Movement alone is never evidence for deleting a key. */
object MotionFusion {
    fun estimate(acceleration:Double?,rotation:Double?,contact:Double?,tap:Tap?):Double? {
        val signals=listOfNotNull(acceleration,rotation).filter { it in 0.0..1.0 }
        val base=signals.maxOrNull() ?: return null
        if(base>=.8 || tap==null || contact==null || contact !in .0..1.0 || base==0.0) return base
        val excursion=sqrt((tap.at(0)-tap.at(1)).squared)
        val unsteady=max(excursion,tap.trace.length*.5).coerceIn(0.0,1.0)
        val agreement=if(signals.size==2) signals.min() else 0.0
        val weight=if(tap.posture==1) .6 else 1.0
        return (base+weight*(contact*unsteady*.35+agreement*.08)).coerceIn(0.0,1.0)
    }
}
