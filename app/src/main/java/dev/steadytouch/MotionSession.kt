package dev.steadytouch

import android.content.Context
import android.hardware.*
import android.os.*
import kotlin.math.*

class MotionSession(ctx: Context, val report: (String)->Unit): SensorEventListener {
    private val sensors = ctx.getSystemService(SensorManager::class.java)
    private val samples = mutableMapOf<Int,MutableList<Pair<Long,FloatArray>>>()
    private val handler = Handler(Looper.getMainLooper())
    fun start() {
        for(type in listOf(Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE)) {
            sensors.getDefaultSensor(type)?.let {
                if(sensors.registerListener(this,it,20000)) samples[type] = mutableListOf()
            }
        }
        if(samples.isEmpty()) { report("No supported motion sensors"); return }
        report("Measuring device motion…")
        handler.postDelayed({
            sensors.unregisterListener(this)
            report(samples.map { (type,data) ->
                (if(type==Sensor.TYPE_GYROSCOPE) "Rotation" else "Acceleration") + "  ·  " + estimate(data)
            }.joinToString("\n"))
            samples.clear()
        },8000)
    }
    private fun estimate(data:List<Pair<Long,FloatArray>>):String {
        if(data.size<200 || data.zipWithNext().any { (a,b) -> b.first-a.first > 150000000 }) return "Insufficient samples"
        val means=(0..2).map { axis -> data.map { it.second[axis].toDouble() }.average() }
        val power=data.sumOf { (_,v) -> means.indices.sumOf { (v[it]-means[it]).pow(2) } }
        if(power / data.size < 1e-6) return "Still"
        val peaks=(16..96).map { bin ->
            val hz=bin/8.0
            val total=means.indices.sumOf { axis ->
                var re=0.0; var im=0.0
                for((t,v) in data) {
                    val phase=2*PI*hz*(t-data.first().first)*1e-9
                    val delta=v[axis]-means[axis]
                    re+=delta*cos(phase); im+=delta*sin(phase)
                }
                re*re+im*im
            }
            hz to 2*total/(data.size*power)
        }
        val best=peaks.maxBy { it.second }
        return if(best.second<.15) "No clear rhythm" else "%.1f Hz device rhythm".format(best.first)
    }
    fun stop() { handler.removeCallbacksAndMessages(null); sensors.unregisterListener(this); samples.clear() }
    override fun onSensorChanged(e:SensorEvent) { samples[e.sensor.type]?.add(e.timestamp to e.values.copyOf()) }
    override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int) {}
}
