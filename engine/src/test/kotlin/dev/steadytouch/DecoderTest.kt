package dev.steadytouch

import kotlin.test.*

class DecoderTest {
    private fun tap(c: Char, time: Long = 0, dx: Double = 0.0) =
        Tap(c, time, time+40, List(3) { centers.getValue(c)+Point(dx,0.0) })
    private val labels = centers.keys.map { Label(it, tap(it, dx = -.25)) }
    private val model = Trainer.fit(labels, listOf(230,250,300))!!
    @Test fun sparse() = assertNull(Trainer.fit(labels.take(10), emptyList()))
    @Test fun edge() = assertEquals(Decision.Replace('m'), Decoder(model).decide(tap('n',dx=.48)))
    @Test fun protectedCenter() = assertEquals(Decision.Keep('n'), Decoder(model).decide(tap('n')))
    @Test fun plain() = assertEquals(Decision.Keep('n'), Decoder(null).decide(tap('n',dx=.48)))
    @Test fun overlap() {
        val d = Decoder(model)
        d.decide(tap('e'))
        assertIs<Decision.Keep>(d.decide(tap('e',55).copy(overlap=true)))
    }
    @Test fun bounceDoesNotRearm() {
        val d = Decoder(model)
        d.decide(tap('e'))
        assertEquals(Decision.Suppress,d.decide(tap('e',60)))
        assertIs<Decision.Keep>(d.decide(tap('e',145)))
    }
    @Test fun doubles() {
        val d = Decoder(model)
        for ((i,c) in "coffee".withIndex()) assertIs<Decision.Keep>(d.decide(tap(c,i*280L)))
    }
    @Test fun differingKeys() {
        val d = Decoder(model)
        d.decide(tap('e'))
        assertIs<Decision.Keep>(d.decide(tap('t',55)))
    }
    @Test fun untrainedTiming() {
        val d = Decoder(Trainer.fit(labels, emptyList()))
        d.decide(tap('e'))
        assertIs<Decision.Keep>(d.decide(tap('e',45)))
    }
    @Test fun errors() = assertEquals(2,editDistance("meet me","meeet ne"))
}
