package dev.steadytouch

import kotlin.test.*

class PracticeTest {
    private fun sample(c: Char, ms: Long = 0, offset: Double = 0.0, hold: Long=60) =
        Tap(c, ms, ms+hold, List(3) { centers.getValue(c)+Point(offset,0.0) })
    private fun word(s:String) = s.mapIndexed { index,c -> sample(c,index*270L) }

    @Test fun assistanceWithoutSetup() {
        val d=Decoder(starter)
        assertIs<Decision.Keep>(d.decide(sample('e')))
        assertIs<Decision.Suppress>(d.decide(sample('e',120,.28,109)))
    }
    @Test fun calibrationSkippedTiming() {
        val d=Decoder(starter.copy(window=0).ready())
        d.decide(sample('e'))
        assertIs<Decision.Suppress>(d.decide(sample('e',120)))
    }
    @Test fun reversibleEdgeHint() {
        val d=Decoder(starter)
        assertEquals(Decision.Keep('n'),d.decide(sample('n',offset=.46)))
        assertEquals('m',d.alternative)
        d.decide(sample('n',300))
        assertNull(d.alternative)
    }
    @Test fun keepsPurposefulDouble() {
        val d=Decoder(starter)
        word("coffee").forEach { assertIs<Decision.Keep>(d.decide(it)) }
    }
    @Test fun recognizesRapidBurstWithLongerContacts() {
        val d=Decoder(starter)
        val decisions=List(6) { d.decide(sample('e',it*205L,if(it%2==0) .18 else -.18,80)) }
        assertIs<Decision.Keep>(decisions.first())
        assertTrue(decisions.count { it==Decision.Suppress } >= 2)
    }
    @Test fun threeCsLeaveOHighlighted() {
        val lesson=WordPractice()
        word("meet").forEach { lesson.hit(it) }
        lesson.advance()
        word("ccc").forEach { lesson.hit(it) }
        assertEquals('o',lesson.target)
        assertEquals(1,lesson.index)
        lesson.hit(sample('z',900))
        assertEquals('o',lesson.target)
        word("offee").forEach { lesson.hit(it) }
        assertEquals(10,lesson.completed)
    }
    @Test fun rapidExtraIsNotTheIntentionalSecondE() {
        val lesson=WordPractice()
        lesson.hit(sample('m'))
        lesson.hit(sample('e',200))
        assertEquals(WordPractice.Result.EXTRA,lesson.hit(sample('e',270)))
        assertTrue(lesson.double)
        lesson.hit(sample('e',410))
        assertEquals('t',lesson.target)
        lesson.hit(sample('e',620))
        assertEquals('t',lesson.target)
    }
    @Test fun acceptsAnEdgeMissButProtectsNextTarget() {
        val lesson=WordPractice()
        lesson.hit(sample('n',offset=.48))
        assertEquals('e',lesson.target)
        lesson.hit(sample('n',120))
        assertEquals('e',lesson.target)
    }
    @Test fun fourWordsTrainAimAndRhythm() {
        val lesson=WordPractice()
        lesson.words.forEach { w -> word(w).forEach { lesson.hit(it) }; lesson.advance() }
        val p=assertNotNull(lesson.profile())
        assertEquals(19,p.count)
        assertTrue(p.window in 65..120)
    }
}
