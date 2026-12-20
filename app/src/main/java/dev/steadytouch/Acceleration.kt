package dev.steadytouch

import android.os.Build

/** Fixed public input only. Benchmarking never changes the active backend. */
object Acceleration {
    private external fun run(weights:FloatArray,reference:Float):String
    fun benchmark():String {
        val x=DoubleArray(14) { it/14.0 }
        val reference=NeuralRepair.score(x)
        repeat(20){ NeuralRepair.score(x) }
        var sum=0.0
        val start=System.nanoTime()
        repeat(200) { sum+=NeuralRepair.score(x) }
        val elapsed=(System.nanoTime()-start)/200000.0
        if(!sum.isFinite() || !NeuralRepair.available) return "Ranking weights unavailable"
        val hardware=if(Build.VERSION.SDK_INT<29) "Requires API 29 for hardware checks" else runCatching {
            System.loadLibrary("probe")
            run(NeuralRepair.packed(),reference.toFloat()).trim()
        }.getOrDefault("Hardware benchmark unavailable")
        return "CPU  %.1f us\n%s".format(elapsed,hardware)
    }
}
