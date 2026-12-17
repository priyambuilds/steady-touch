package dev.steadytouch

import kotlin.math.*

/** A temporary change in extra-contact odds inferred only from prior model scores.
 * Never count a decoder decision as a label. A low score cannot earn a boost. */
internal class BurstEvidence {
    private var mass=0.0
    private var extras=0.0

    fun reset() {
        mass=0.0
        extras=0.0
    }

    fun observe(score:Double,gap:Long?):Double {
        if(gap==null || gap>=600) {
            reset()
            return 0.0
        }
        val decay=exp(-gap/600.0)
        extras*=decay
        mass*=decay
        // Half of generated sequences have bursts, with 0.34 * 2.2 added contacts per letter.
        val trainingOdds=.5*.34*2.2
        val base=trainingOdds/(1+trainingOdds)
        val rate=(extras+2*base)/(mass+2)
        val shift=ln(rate/(1-rate)/trainingOdds).coerceIn(0.0,2.0)
        extras+=score
        mass++
        return shift*max(0.0,2*score-1)
    }
}
