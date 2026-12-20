package dev.steadytouch

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.*
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** A single worker owns all JNI calls. No queue of past messages. */
object LocalRanker {
    private const val bytes=491400032L
    private const val larger=1117320736L
    private const val largerHash="6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e"
    private const val hash="74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db"
    private external fun choose(path:String,choices:Array<String>,penalties:DoubleArray):Int
    private external fun release()
    private val executor=Executors.newSingleThreadExecutor()
    private val busy=AtomicBoolean(false)
    private val loaded by lazy { runCatching { System.loadLibrary("steady") }.isSuccess }
    private val main=Handler(Looper.getMainLooper())
    private val evict=Runnable { trim() }
    @Volatile private var ready=false
    @Volatile private var checked=false
    private var preparing=false
    private var lastModified=0L
    private fun model(ctx:Context)=File(ctx.noBackupFilesDir,"qwen.gguf")
    fun status()=when {
        ready -> "Qwen verified · on device"
        checked -> "Core models only · Qwen unavailable"
        else -> "Checking optional model…"
    }
    private fun matches(file:File):Boolean {
        val expected=when(file.length()){bytes->hash;larger->largerHash;else->return false}
        val digest=MessageDigest.getInstance("SHA-256")
        file.inputStream().use { stream ->
            val buf=ByteArray(262144)
            while(true) {
                val n=stream.read(buf)
                if(n<0) break
                digest.update(buf,0,n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }==expected
    }
    @Synchronized fun prepare(ctx:Context) {
        val file=model(ctx)
        if(preparing || checked && lastModified==file.lastModified()) return
        preparing=true
        executor.execute {
            val stamp=file.lastModified()
            ready=runCatching { matches(file) && loaded }.getOrDefault(false)
            synchronized(this) { lastModified=stamp; checked=true; preparing=false }
        }
    }
    fun install(ctx:Context,uri:Uri,done:(Boolean)->Unit) {
        val app=ctx.applicationContext
        executor.execute {
            val tmp=File(app.noBackupFilesDir,"import.tmp")
            val ok=runCatching {
                check(loaded)
                checkNotNull(app.contentResolver.openInputStream(uri)).use { src ->
                    tmp.outputStream().use { dst ->
                        val buf=ByteArray(131072)
                        var size=0L
                        while(true) {
                            val n=src.read(buf)
                            if(n<0) break
                            size+=n
                            require(size<=larger)
                            dst.write(buf,0,n)
                        }
                    }
                }
                check(matches(tmp))
                release()
                check(tmp.renameTo(model(app)))
                synchronized(this) { lastModified=model(app).lastModified(); checked=true; ready=true }
            }.isSuccess
            tmp.delete()
            main.post { done(ok) }
        }
    }
    fun trim() {
        main.removeCallbacks(evict)
        if(ready) executor.execute { release() }
    }
    fun grammar(ctx:Context,plan:GrammarChoice,done:(PauseRepair)->Unit):Boolean =
        submit(ctx.applicationContext,listOf(plan.literal,plan.alternate),null){choice->
            plan.accept(choice)?.let(done)
        }
    fun readyToUse()=ready
    fun measure(ctx:Context,report:(Boolean)->Unit)=submit(ctx.applicationContext,
        listOf("the book is on the table","the book is on the tablet"),report) {}
    fun verifier(ctx:Context,onResult:((Boolean)->Unit)?=null,stats:PracticeStats?=null):SentenceVerifier {
        val app=ctx.applicationContext
        prepare(app)
        return SentenceVerifier { options,done ->
            val started=submit(app,options,onResult) { choice ->
                if(choice!=null) stats?.rankAlternative()
                done(choice)
            }
            stats?.rankRequest(started)
        }
    }
    private fun submit(app:Context,options:List<String>,onResult:((Boolean)->Unit)?,done:(String?)->Unit):Boolean {
        val file=model(app)
        val power=app.getSystemService(PowerManager::class.java)
        val manager=app.getSystemService(ActivityManager::class.java)
        if(options.size !in 2..5 || !ready || power.isPowerSaveMode ||
            (Build.VERSION.SDK_INT>=29 && power.currentThermalStatus>=PowerManager.THERMAL_STATUS_SEVERE) ||
            !busy.compareAndSet(false,true)) return false
        main.removeCallbacks(evict)
        val start=SystemClock.elapsedRealtime()
        executor.execute {
            val selected=runCatching {
                val mem=ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }
                if(mem.lowMemory || mem.availMem<file.length()+mem.threshold || file.lastModified()!=lastModified ||
                    app.flag("private")) { release(); -1 }
                else choose(file.absolutePath,options.toTypedArray(),
                    DoubleArray(options.size) { if(it==0) 0.0 else 2.25 })
            }.getOrDefault(-1)
            busy.set(false)
            main.post {
                main.removeCallbacks(evict)
                main.postDelayed(evict,45000)
                if(!app.flag("private")) {
                    onResult?.invoke(selected>=0)
                    if(SystemClock.elapsedRealtime()-start<4000 && selected>0)
                        done(options.getOrNull(selected))
                }
            }
        }
        return true
    }
}
