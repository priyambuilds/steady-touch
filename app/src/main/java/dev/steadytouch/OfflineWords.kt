package dev.steadytouch

import android.content.Context

object OfflineWords {
    @Volatile var model: Words? = null
        private set
    private var started=false
    @Synchronized fun load(ctx: Context) {
        if(started) return
        started=true
        val assets=ctx.applicationContext.assets
        kotlin.concurrent.thread(name="SteadyTouch dictionary", isDaemon=true) {
            model=runCatching { assets.open("english.txt").bufferedReader().useLines { Words(it) } }.getOrNull()
        }
    }
}
