package dev.steadytouch

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** UI-thread coordinator. The worker has a snapshot, never an InputConnection. */
class PauseReview(ctx:Context,private val phrases:()->List<String> = { Shortcuts.items }) {
    private val app=ctx.applicationContext
    private val handler=Handler(Looper.getMainLooper())
    private val load=ReviewLoad()
    private val power=app.getSystemService(android.os.PowerManager::class.java)
    private val manager=app.getSystemService(android.app.ActivityManager::class.java)
    private fun budget()= !power.isPowerSaveMode && !manager.isLowRamDevice &&
        (android.os.Build.VERSION.SDK_INT<29 || power.currentThermalStatus<android.os.PowerManager.THERMAL_STATUS_MODERATE)
    private val pace=SentencePace()
    private var track=SentenceTrack()
    fun configure(profile:Profile?){
        clear()
        track=SentenceTrack(profile)
    }
    private var lineage=0L
    private var latest=""
    private var sink:((PauseRepair)->Boolean)?=null
    private var lastStart=0L
    private val ledger=DraftLedger()
    private val epoch=ReviewEpoch()
    private var scheduled:Runnable?=null
    private var waitForBoundary=false
    private val busy=AtomicBoolean(false)
    fun interrupt() {
        scheduled?.let { handler.removeCallbacks(it) }
        scheduled=null
        epoch.cancel()
    }
    fun clear(protect:Boolean=false) {
        interrupt()
        lineage++;latest="";sink=null;lastStart=0L
        ledger.clear();load.reset();track.reset();pace.reset()
        waitForBoundary=protect
    }
    private fun enabled()= app.flag("pauseReview",true) && !app.flag("private") && app.flag("words",true) &&
        app.options().let { it.aim && it.repeats && it.strength>0 }
    fun add(key:Char,tap:Tap?,risk:Double,text:String,paths:List<String>,stats:PracticeStats?=null,
            apply:(PauseRepair)->Boolean) {
        interrupt()
        if(!enabled()) { clear();return }
        if(waitForBoundary) {
            if(key in " .?!\n") waitForBoundary=false
            return
        }
        if(tap!=null){pace.observe(tap.down);load.observe(tap.down,tap.overlap,risk)}
        if(!text.startsWith(latest) || text.endsWith("\n\n") || risk>=.35 || tap?.overlap==true)lineage++
        latest=text
        sink=if(stats!=null)apply else null
        track.push(key,tap,risk,text,paths)
        if(text.length<5 || text.none { it.isWhitespace() }) return
        val token=epoch.ticket()
        var retry=false
        val task=object:Runnable {
            override fun run(){
                scheduled=null
                if(!epoch.valid(token) || !enabled()) return
                val words=OfflineWords.model ?: return
                val snapshot=track.freeze(text) ?: return
                val view=ledger.update(snapshot)
                if(snapshot.spans.size<2)return
                if(!busy.compareAndSet(false,true)){
                    if(!retry){
                        retry=true
                        scheduled=this
                        handler.postDelayed(this,180L)
                    }
                    return
                }
                val start=SystemClock.uptimeMillis()
                lastStart=start
                val chain=lineage
                val profile=ProfileStore.current
                val learn=app.flag("learn")
                val personal=if(learn) profile?.learning ?: Learning() else Learning()
                val explicit=if(learn)Shortcuts.items else emptyList()
                val saved=phrases()
                val protected=saved.flatMap { it.split(' ') }.toSet()
                val flow=app.flag("flow",true) && budget()
                worker.execute {
                    val mixed=MixedWriting.active(snapshot)
                    val custom=if(flow && !mixed)PersonalReview.find(snapshot,explicit,words) else null
                    val joint=when {
                        mixed && flow -> MixedWriting.review(snapshot,protected)
                        mixed -> null
                        custom!=null -> custom
                        else -> runCatching { JointSentence(words,personal,protected,flow).repair(snapshot) }.getOrNull()
                    }
                    val second=if(!mixed && flow && joint==null)runCatching{ParagraphReview.plan(snapshot,view,words,protected)}.getOrNull() else null
                    val repair=joint ?: second?.takeIf{it.direct}?.choice?.let{it.accept(it.alternate)}
                    val elapsed=SystemClock.uptimeMillis()-start
                    handler.post {
                        busy.set(false)
                        val fresh=(!flow || app.flag("flow",true) && budget()) && chain==lineage && enabled() && profile===ProfileStore.current &&
                            app.flag("learn")==learn && saved==phrases() && (!learn || explicit==Shortcuts.items) && SystemClock.uptimeMillis()-start<650
                        val valid=fresh && epoch.valid(token)
                        if(flow && fresh && !valid && repair!=null && sink!=null){
                            val rebased=AppendReview.merge(text,latest,repair)
                            val state=track.freeze(latest)
                            if(rebased!=null && state!=null && ReviewSafety.allows(latest,rebased.text,protected) && sink?.invoke(rebased)==true){
                                interrupt()
                                latest=rebased.text
                                track.revised(state,latest,true)
                                track.freeze(latest)?.let{ledger.update(it,true)}
                                stats?.review(elapsed,true,rebased,true)
                                return@post
                            }
                        }
                        // A saved spelling may be the destination of a personal edit.
                        val locks=if(custom==null)protected else protected-explicit.flatMap{it.split(" ")}.toSet()
                        val changed=valid && repair!=null && ReviewSafety.allows(text,repair.text,locks) && apply(repair)
                        if(changed){
                            latest=repair.text
                            track.revised(snapshot,repair.text,RepairKind.SPACING !in repair.kinds)
                            track.freeze(repair.text)?.let { ledger.update(it,true) }
                        }
                        if(valid && !mixed && repair==null && app.flag("grammar",true) && LocalRanker.readyToUse()){
                            val plan=second?.choice ?: ParagraphLanguage.propose(text.drop(snapshot.prefix.length),protected)?.let { it.copy(result=snapshot.prefix+it.result) }
                            if(plan!=null){
                                val started=LocalRanker.grammar(app,plan){fix->
                                    if(epoch.valid(token) && enabled() && (!flow || app.flag("flow",true) && budget()) && app.flag("grammar",true) &&
                                        profile===ProfileStore.current && app.flag("learn")==learn && saved==phrases() && (!learn || explicit==Shortcuts.items) &&
                                        SystemClock.uptimeMillis()-start<2200 && ReviewSafety.allows(text,fix.text,protected) && apply(fix)){
                                        latest=fix.text
                                        track.revised(snapshot,fix.text,true)
                                        track.freeze(latest)?.let{ledger.update(it,true)}
                                        stats?.rankAlternative()
                                    }
                                }
                                stats?.rankRequest(started)
                            }
                        }
                        stats?.review(elapsed,valid,repair,changed)
                    }
                }
            }
        }
        scheduled=task
        val delay=when{
            !app.flag("adaptivePause",true) -> 780L
            stats!=null && key==' ' && track.needsReview() && SystemClock.uptimeMillis()-lastStart>=350 -> 1L
            key in " .?!\n" && track.needsReview() -> 115L
            load.elevated && key==' ' && app.flag("flow",true) && budget() -> 240L
            key in ".?!\n" -> 320L
            key==' ' && text.length>=20 -> (pace.delay*2/3).coerceAtLeast(450L)
            else -> pace.delay
        }
        handler.postDelayed(task,delay)
    }
    companion object {
        private val worker=Executors.newSingleThreadExecutor()
    }
}
