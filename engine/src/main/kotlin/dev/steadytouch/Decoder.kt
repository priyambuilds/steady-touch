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
data class Tap(val key: Char, val down: Long, val up: Long, val points: List<Point>, val overlap: Boolean = false) {
    fun at(mode: Int) = points[mode]
}
data class Label(val expected: Char, val tap: Tap)
data class Profile(val mode: Int, val bias: Point, val offsets: Map<Char,Point>, val window: Long, val count: Int)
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
            val loss = (samples.sumOf { (it.second - median).squared } + labels.size - samples.size) / labels.size
            if (loss > .28) return@mapNotNull null
            val bias = median * min(1.0, .36 / max(.001, sqrt(median.squared)))
            val offsets = samples.groupBy({ it.first }, { it.second }).mapValues { (_, points) ->
                val shift = points.fold(bias * 8.0, Point::plus) * (1.0 / (8 + points.size))
                shift * min(1.0, .4 / max(.001, sqrt(shift.squared)))
            }
            val gaps = doubles.filter { it in 1..2000 }.sorted()
            val window = if (gaps.size >= 3) (gaps.first() * .42).toLong().coerceAtMost(120) else 0
            loss to Profile(mode, bias, offsets, window, samples.size)
        }
        return fits.minByOrNull { it.first }?.second
    }
}

sealed interface Decision {
    data class Keep(val key: Char): Decision
    data class Replace(val key: Char): Decision
    data object Suppress: Decision
}

class Decoder(private val profile: Profile?, private val options: Options = Options()) {
    private var last: Tap? = null
    fun clear() { last = null }
    fun decide(tap: Tap): Decision {
        val raw = tap.key
        val keep = Decision.Keep(raw)
        val prev = last
        clear()
        if (profile == null || tap.overlap || raw !in centers || options.strength == 0) return keep
        val point = tap.at(profile.mode)
        val strength = options.strength.coerceIn(0,100) / 100.0
        val origin = centers.getValue(raw)
        if (options.aim && (tap.at(1) - origin).squared > .085 &&
            (point - origin).squared < 1.0) {
            val scores = centers.filter { (_, p) -> (p - origin).squared <= 2.01 }
                .map { (key, p) -> key to (point - (p + (profile.offsets[key] ?: profile.bias))).squared }
                .sortedBy { it.second }
            val (key, best) = scores.first()
            if (key != raw && best < .34 && scores[1].second - best > .28 - strength * .22) {
                return Decision.Replace(key)
            }
        }
        if (options.repeats && prev?.key == raw && profile.window > 0 &&
            tap.down - prev.up in 0 until (profile.window * (.6 + .7 * strength)).toLong() &&
            (prev.at(profile.mode) - point).squared < .065 && tap.up - tap.down in 1..85) {
            last = prev
            return Decision.Suppress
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
