package dev.steadytouch

import kotlin.math.*

val rows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
data class Point(val x: Double, val y: Double) {
    operator fun minus(p: Point) = Point(x - p.x, y - p.y)
    operator fun plus(p: Point) = Point(x + p.x, y + p.y)
    operator fun times(scale: Double) = Point(x * scale, y * scale)
    val squared get() = x*x + y*y
}
val centers = buildMap {
    rows.forEachIndexed { y, row ->
        row.forEachIndexed { x, c -> put(c, Point((10 - row.length)/2.0 + x + .5, y + .5)) }
    }
}
data class Tap(val key: Char, val down: Long, val up: Long, val points: List<Point>, val overlap: Boolean = false, val trace:Trace=Trace(),val posture:Int=0) {
    fun at(mode: Int) = points[mode]
}
data class Label(val expected: Char, val tap: Tap)
data class Profile(val mode: Int, val bias: Point, val offsets: Map<Char,Point>, val window: Long, val count: Int,
                   val learning: Learning = Learning(), val axisWeight: Double = 1.0, val motor:Motor=Motor(),
                   val spread:Map<Char,Spread> = emptyMap())
data class Options(val aim: Boolean = true, val repeats: Boolean = true, val strength: Int = 50)

object Trainer {
    private fun List<Double>.median() = sorted()[size/2]
    fun fit(labels: List<Label>, doubles: List<Long>): Profile? {
        if (labels.size < 12) return null
        // Initial, release and trajectory average. Prefer release on ties.
        val fits = listOf(1,0,2).mapNotNull { mode ->
            val samples = labels.map { it.expected to (it.tap.at(mode) - centers.getValue(it.expected)) }
                .filter { it.second.squared < 1.0 && it.second.squared.isFinite() }
            if (samples.size < max(12, labels.size * 3/4)) return@mapNotNull null
            val median = Point(samples.map { it.second.x }.median(), samples.map { it.second.y }.median())
            // Leave each target out when comparing coordinate representations.
            val loss = (samples.indices.sumOf { i ->
                val point = samples[i].second
                val others = samples.filterIndexed { j, _ -> i != j }
                val heldOutCenter = Point(others.map { it.second.x }.median(), others.map { it.second.y }.median())
                (point - heldOutCenter).squared
            } + labels.size - samples.size) / labels.size
            if (loss > .28) return@mapNotNull null
            val bias = median * min(1.0, .36 / max(.001, sqrt(median.squared)))
            val offsets = samples.groupBy({ it.first }, { it.second }).mapValues { (_, points) ->
                val shift = points.fold(bias * 8.0, Point::plus) * (1.0 / (8 + points.size))
                shift * min(1.0, .4 / max(.001, sqrt(shift.squared)))
            }
            val gaps = doubles.filter { it in 1..2000 }.sorted()
            val window = if (gaps.size >= 3) (gaps[(gaps.size-1)/2] * .43).toLong().coerceIn(65,120) else 0
            // Regularized diagonal precision ratio. Reduce influence of a noisier axis.
            val vx = .04 + samples.map { (it.second.x - median.x).pow(2) }.average()
            val vy = .04 + samples.map { (it.second.y - median.y).pow(2) }.average()
            val weight = sqrt(vy / vx).coerceIn(.7, 1.4)
            loss to Profile(mode, bias, offsets, window, samples.size, axisWeight = weight)
        }
        return fits.minByOrNull { it.first }?.second
    }
}

sealed interface Decision {
    data class Keep(val key: Char): Decision
    data class Replace(val key: Char): Decision
    data object Suppress: Decision
}

private val neighbors = centers.mapValues { (_, origin) ->
    centers.filterValues { (it - origin).squared <= 2.01 }.keys
}

class Decoder(private val profile: Profile?, private val options: Options = Options()) {
    private var last: Tap? = null
    private var latest: Tap? = null
    private var run = 0
    var alternative: Char? = null
        private set
    var feedback: Feedback? = null
        private set

    fun clear() { last = null; latest = null; run = 0; feedback = null; alternative = null }

    fun decide(tap: Tap, motion: Double = 0.0, likelyDouble: Boolean? = null): Decision {
        val raw = tap.key
        val keep = Decision.Keep(raw)
        val prev = last
        val recent = latest
        val priorRun = run
        clear()
        if (profile == null || tap.overlap || raw !in centers || options.strength <= 0 ||
            tap.up < tap.down || tap.points.size < 3 || tap.points.any { !it.squared.isFinite() }) return keep
        val risk = if (motion.isFinite()) motion.coerceIn(0.0,1.0) else 0.0
        // Large movement or a deliberate slide is ambiguous. Also break the repeat chain.
        if (risk >= .8 || (tap.at(0) - tap.at(1)).squared > .36) return keep
        val point = tap.at(profile.mode)
        val strength = options.strength.coerceIn(0,100) / 100.0
        val origin = centers.getValue(raw)
        val adaptation = profile.learning[raw]
        val gap = if (prev == null) -1L else tap.down - prev.up
        // Same raw cell can contain two different learned targets.
        val crossing=profile.spread.isNotEmpty() && prev?.key==raw && options.aim &&
            (prev.at(1)-tap.at(1)).squared>.16 && (prev.at(1)-origin).squared<.05
        val rapid = prev?.key == raw && gap in 0..160 && !crossing
        // Follow a physical contact cluster across key boundaries. Limit both drift
        // from the accepted contact and the gap since the most recent contact.
        latest=tap
        run=1
        if (!crossing && options.repeats && profile.window>0 && prev!=null && recent!=null &&
            risk<.35 && gap in 0..1650 && priorRun<10 && adaptation.repeatScale>=.95 &&
            profile.learning[prev.key].repeatScale>=.95) {
            val interval=tap.down-recent.up
            val duration=tap.up-tap.down
            val drift=(tap.at(1)-prev.at(1)).squared
            val travel=(tap.at(1)-recent.at(1)).squared
            val stable=(tap.at(0)-tap.at(1)).squared < .14
            val speed=(.55+.9*strength)*(1-risk)
            val same=prev.key==raw
            val continuing=priorRun>=2
            val limit=when {
                !same -> if(continuing) 125 else 95
                continuing -> 165
                likelyDouble==false -> 155
                else -> 0
            }
            val radius=when {
                same -> if(continuing) .64 else .48
                continuing -> .59
                else -> .38
            }
            val clustered=drift<radius*radius && travel<.49 &&
                interval in 0..(limit*speed).toLong() && limit>0 && duration in 0..170 && stable
            // A double after a very short bounce can still be intentional.
            if(same && interval in 0..165 && travel<.32 && stable) run=priorRun+1
            val protect=likelyDouble!=false && gap<=120 && same
            if(clustered && !protect) {
                last=prev
                run=priorRun+1
                feedback=Feedback.Repeat(raw,interval)
                return Decision.Suppress
            }
        }
        if (options.aim && (tap.at(1) - origin).squared > .085 && (point - origin).squared < 1.0) {
            var best = Double.POSITIVE_INFINITY
            var second = best
            var winner = raw
            for (key in neighbors.getValue(raw)) {
                val score = profile.spatialCost(point,key)
                if (score < best) {
                    second = best
                    best = score
                    winner = key
                } else if (score < second) second = score
            }
            if (winner != raw) {
                val margin = .28 - strength * .22 + adaptation.caution + .6 * risk
                // Never turn a disputed spatial decision into a deletion.
                if (rapid || best >= .34 || second - best <= margin) {
                    last = tap
                    if(!rapid && best < .5) alternative = winner
                    return keep
                }
                last=tap
                feedback = Feedback.Aim(raw,winner,point)
                return Decision.Replace(winner)
            }
        }
        if (options.repeats && rapid && prev != null && profile.window > 0) {
            val window = profile.window * (.6 + .7 * strength) * adaptation.repeatScale * (1 - risk)
            val distance = (prev.at(profile.mode) - point).squared
            if (likelyDouble==true && gap>=55 && tap.up-tap.down>=45) {
                last=tap
                return keep
            }
            if (gap < window.toLong() && distance < .115 && tap.up - tap.down in 0..120 &&
                (tap.at(0) - tap.at(1)).squared < .09) {
                last = prev
                run=priorRun+1
                feedback = Feedback.Repeat(raw,gap)
                return Decision.Suppress
            }
        }
        if (options.aim && !rapid && risk < .35 && (tap.at(1)-origin).squared > .115) {
            val neighbor = neighbors.getValue(raw).filter { it!=raw }.minByOrNull {
                (centers.getValue(it)-tap.at(1)).squared
            }
            if(neighbor!=null && (centers.getValue(neighbor)-tap.at(1)).squared < .45) alternative=neighbor
        }
        last = tap
        return keep
    }
}

fun editDistance(a: String, b: String): Int {
    var prev = IntArray(b.length + 1) { it }
    for ((i,c) in a.withIndex()) {
        val next = IntArray(b.length + 1)
        next[0] = i+1
        for ((j,d) in b.withIndex()) next[j+1] = minOf(next[j]+1, prev[j+1]+1, prev[j]+if(c==d) 0 else 1)
        prev = next
    }
    return prev.last()
}
