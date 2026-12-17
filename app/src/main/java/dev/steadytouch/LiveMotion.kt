package dev.steadytouch

import android.content.Context
import android.hardware.*
import android.os.SystemClock

/** A listener belongs to a single eligible keyboard session. */
class LiveMotion(ctx: Context) : SensorEventListener {
    private val manager = ctx.getSystemService(SensorManager::class.java)
    private val accel = MotionWindow()
    private val gyro = MotionWindow()
    private var active = false

    private var x=0.0
    private var z=0.0
    private var samples=0
    private var last=0L
    // Orientation is a weak grip proxy, never an assertion about the user's hand.
    fun posture():Int=when {
        !active || samples<8 || SystemClock.elapsedRealtimeNanos()-last !in 0..150_000_000L -> 0
        z>8.9 -> 1
        x < -2.2 -> 2
        x > 2.2 -> 3
        else -> 4
    }
    fun enable(allowed: Boolean) {
        if (!allowed) {
            if (active) manager.unregisterListener(this)
            active = false
            x=0.0; z=0.0; samples=0
            accel.clear()
            gyro.clear()
        } else if (!active) {
            for (kind in listOf(Sensor.TYPE_ACCELEROMETER,Sensor.TYPE_GYROSCOPE)) {
                val sensor = manager.getDefaultSensor(kind) ?: continue
                if (manager.registerListener(this,sensor,20_000)) active = true
            }
        }
    }

    fun risk(): Double? {
        if (!active) return null
        val now = SystemClock.elapsedRealtimeNanos()
        val a = accel.risk(now,false)
        val g = gyro.risk(now,true)
        return if (a == null) g else maxOf(a,g ?: 0.0)
    }

    override fun onSensorChanged(e: SensorEvent) {
        if (!active) return
        val window = if (e.sensor.type == Sensor.TYPE_GYROSCOPE) gyro else accel
        if(window===accel) {
            val weight=if(samples==0) 1.0 else .12
            x+=weight*(e.values[0]-x); z+=weight*(e.values[2]-z)
            samples++; last=e.timestamp
        }
        window.add(e.timestamp,e.values[0].toDouble(),e.values[1].toDouble(),e.values[2].toDouble())
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
