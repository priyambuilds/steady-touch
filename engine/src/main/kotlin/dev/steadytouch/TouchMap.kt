package dev.steadytouch

import kotlin.math.*

/** Diagonal spread in squared pitches. The center lives in Profile.offsets. */
data class Spread(val x:Double,val y:Double)

/** Pool nearby labels, so a single bad match cannot relocate a key on its own. */
internal fun Profile.withTouchMap(labels:List<Label>):Profile? {
    val samples=labels.mapNotNull { label ->
        val origin=centers.getValue(label.expected)
        val residual=label.tap.at(mode)-origin
        if(residual.squared<=.48 && !label.tap.overlap) origin to residual else null
    }
    if(samples.size<16 || samples.map { it.first }.distinct().size<10) return null
    val offsets=mutableMapOf<Char,Point>()
    val spread=mutableMapOf<Char,Spread>()
    for((k,center) in centers) {
        val weights=samples.map { (origin,_) ->
            val distance=(origin-center).squared
            if(distance==0.0) 2.0 else exp(-distance/3.0)
        }
        val mass=weights.sum()
        var mean=bias
        // Two robust updates with three pseudo-observations at the pooled offset.
        repeat(2) {
            var sum=bias*3.0
            var weight=3.0
            samples.forEachIndexed { i,(_,v) ->
                val w=weights[i]*min(1.0,.32/max(.001,sqrt((v-mean).squared)))
                sum+=v*w
                weight+=w
            }
            mean=sum*(1/weight)
        }
        offsets[k]=mean*min(1.0,.4/max(.001,sqrt(mean.squared)))
        fun variance(axis:(Point)->Double):Double {
            val scatter=samples.indices.sumOf { i ->
                weights[i]*axis(samples[i].second-mean).pow(2).coerceAtMost(.25)
            }
            return ((scatter+motor.variance*6)/(mass+6)).coerceIn(.035,.18)
        }
        spread[k]=Spread(variance { it.x },variance { it.y })
    }
    return copy(offsets=offsets,spread=spread)
}

/** Gaussian negative log likelihood expressed in the decoder's squared pitch units. */
internal fun Profile.spatialCost(point:Point,key:Char):Double {
    val d=point-centers.getValue(key)-offset(key)
    val s=spread[key] ?: return d.x*d.x*axisWeight+d.y*d.y/axisWeight
    return motor.variance*(d.x*d.x/s.x+d.y*d.y/s.y+ln(s.x*s.y/(.035*.035)))
}
