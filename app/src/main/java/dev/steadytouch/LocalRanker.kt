package dev.steadytouch

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

object LocalRanker {
    private external fun choose(path:String,choices:Array<String>,penalties:DoubleArray):Int
    private val executor=Executors.newSingleThreadExecutor()
    private val busy=AtomicBoolean(false)
    private val loaded by lazy { runCatching { System.loadLibrary("steady") }.isSuccess }
    private fun model(ctx:Context)=File(ctx.noBackupFilesDir,"qwen.gguf")
    fun installed(ctx:Context)=model(ctx).length()==491400032L
    data class Result(val proposed:String?,val method:String,val elapsed:Long)
    fun check(ctx:Context,raw:String,points:List<Point?> = emptyList(),done:(Result)->Unit) {
        val file=model(ctx)
        if(!busy.compareAndSet(false,true)) { done(Result(null,"Already checking",0)); return }
        executor.execute {
            val start=android.os.SystemClock.elapsedRealtime()
            val options=OfflineWords.model?.let { Language.candidates(raw,it) } ?: listOf(raw)
            var method="No supported changes"
            val pick=if(options.size<2) 0 else {
                val n=runCatching {
                    if(file.length()==491400032L && loaded) choose(file.absolutePath,options.toTypedArray(),DoubleArray(options.size) { Language.penalty(raw,options[it],points) }) else -1
                }.getOrDefault(-1)
                method=if(n in options.indices) "Qwen 0.5B · offline" else "Offline dictionary"
                if(n in options.indices) n else 1
            }
            val result=Result(options.getOrNull(pick)?.takeUnless { it==raw },method,
                android.os.SystemClock.elapsedRealtime()-start)
            busy.set(false)
            Handler(Looper.getMainLooper()).post { done(result) }
        }
    }
}
