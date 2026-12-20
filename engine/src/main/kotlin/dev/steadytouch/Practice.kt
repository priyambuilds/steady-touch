package dev.steadytouch

/** Plain geometry until the user chooses personalization. Never stored as calibration. */
val starter = Profile(1, Point(0.0,0.0),emptyMap(),105,0)
fun Profile.ready() = if(window == 0L) copy(window=starter.window) else this

/** Each accepted contact labels one prompt. Repeated contacts never shift later labels. */
class WordPractice {
    val words = listOf("meet","coffee","book","smile")
    val total = words.sumOf { it.length }
    private val labels = mutableListOf<Label>()
    private val doubles = mutableListOf<Long>()
    val completed get() = labels.size
    var step = 0
        private set
    var index = 0
        private set
    val word get() = words[step]
    val target get() = word.getOrNull(index)
    val done get() = completed == total
    val double get() = target != null && index>0 && word[index-1]==target
    enum class Result { ACCEPTED, EXTRA, OTHER, COMPLETE }

    fun hit(t: Tap): Result {
        val expected = target ?: return Result.COMPLETE
        val previous = labels.lastOrNull()
        if (t.overlap) return Result.EXTRA
        if (previous != null && previous.tap.key == t.key) {
            // Even a centered repeat of the last key must not count as an adjacent prompt.
            if (expected != t.key || (double && t.down-previous.tap.down < 110)) return Result.EXTRA
        }
        val distance = (t.at(1)-centers.getValue(expected)).squared
        if (!distance.isFinite() || distance > .49) return Result.OTHER
        if (double && previous != null && previous.tap.key == expected && t.key == expected) {
            val gap = t.down-previous.tap.up
            if (gap in 1..1500) doubles.add(gap)
        }
        labels.add(Label(expected,t))
        index++
        return if (target == null) Result.COMPLETE else Result.ACCEPTED
    }

    fun advance() {
        if (target == null && !done) { step++; index=0 }
    }

    fun profile(): Profile? {
        if (!done) return null
        return Trainer.fit(labels,doubles)
    }
}

/** Only counts from the foreground practice pad. No key names or event stream. */
class PracticeStats {
    private var trials=0
    private var proposed=0
    private var applied=0
    private var stale=0
    private var maxWorkerMs=0L
    private var repaired=0
    fun review(ms:Long,valid:Boolean,repair:PauseRepair?,changed:Boolean) {
        trials++
        if(!valid) stale++
        if(repair!=null) proposed++
        if(changed) { applied++; repaired+=repair?.changed ?: 0 }
        maxWorkerMs=maxOf(ms,maxWorkerMs)
    }
    fun pauseReport()="pause trials=$trials proposed=$proposed applied=$applied spans=$repaired stale=$stale maxWorkerMs=$maxWorkerMs"
    private var earlier=0
    private var attempted=0
    private var skipped=0
    private var selected=0
    fun rankRequest(started:Boolean) { attempted++; if(!started) skipped++ }
    fun rankAlternative() { selected++ }
    fun revision(before:String,after:String) {
        val split=before.lastIndexOfAny(charArrayOf(' ','.','?','!'))
        if(split>0 && !after.startsWith(before.take(split+1))) earlier++
    }
    fun contextReport()="context earlier=$earlier requested=$attempted skipped=$skipped selected=$selected"
    private var ranked=0
    private var unavailable=0
    private val timing=IntArray(101)
    fun verified(ok:Boolean) { if(ok) ranked++ else unavailable++ }
    fun recordDecode(nanos:Long) { timing[(nanos/100000).coerceIn(0,100).toInt()]++ }
    fun decoderReport():String {
        val count=timing.sum()
        fun percentile(p:Int):Int {
            var sum=0
            for(i in timing.indices) {
                sum+=timing[i]
                if(sum*100>=count*p) return if(count==0) 0 else (i+1)*100
            }
            return 0
        }
        return "decoder samples=$count p50Us=${percentile(50)} p95Us=${percentile(95)} over10ms=${timing.last()} ranked=$ranked unavailable=$unavailable"
    }
    private var live=0
    private var boundary=0
    private var undone=0
    fun adjusted(onSpace:Boolean) { if(onSpace) boundary++ else live++ }
    fun reverted() { undone++ }
    private var recoveryReady=false
    private var owned=false
    private var resets=0
    fun recovery(ready:Boolean,owns:Boolean){recoveryReady=ready;owned=owns}
    fun lostOwnership(){resets++;recovery(false,false)}
    fun spellingReport()="spelling live=$live space=$boundary undone=$undone ready=$recoveryReady owned=$owned resets=$resets"
    private var contacts=0
    private var repeats=0
    private var filtered=0
    private var acrossKeys=0
    private var changed=0
    private var edges=0
    private var overlap=0
    private var sumGap=0L
    private var sumDuration=0L
    private var sumDistance=0.0
    private var previous: Tap?=null
    fun split() { previous=null }
    fun observe(t: Tap,d: Decision,alternative: Char?) {
        contacts++
        if(t.overlap) overlap++
        if(d is Decision.Suppress) filtered++
        if(d is Decision.Replace) changed++
        if(alternative!=null) edges++
        val last=previous
        if(last!=null && last.key!=t.key && d==Decision.Suppress) acrossKeys++
        if(last?.key==t.key && t.down-last.up in 0..350) {
            repeats++
            sumGap+=t.down-last.up
            sumDuration+=t.up-t.down
            sumDistance+=kotlin.math.sqrt((t.at(1)-last.at(1)).squared)
        }
        previous=t
    }
    fun report(): String {
        val n=maxOf(1,repeats)
        return "practice contacts=$contacts repeats=$repeats filtered=$filtered crossKey=$acrossKeys corrected=$changed edgeOffers=$edges overlap=$overlap meanGapMs=${sumGap/n} meanPressMs=${sumDuration/n} meanDistancePct=${(100*sumDistance/n).toInt()}"
    }
}
