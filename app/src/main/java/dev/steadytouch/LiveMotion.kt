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

    fun enable(allowed: Boolean) {
        if (!allowed) {
            if (active) manager.unregisterListener(this)
            active = false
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
        window.add(e.timestamp,e.values[0].toDouble(),e.values[1].toDouble(),e.values[2].toDouble())
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
