package dev.steadytouch

import kotlin.test.*

class SevereTest {
    @Test fun exportedScores(){
        val scores=assertNotNull(SequenceRepair.severe("please briing thhe boook"))
        assertEquals(13.732566f,scores[9][10],.0001f)
        assertEquals(-2.747083f,scores[9][29],.0001f)
        assertNull(SequenceRepair.severe("x".repeat(193)))
        assertNull(SequenceRepair.severe("123"))
    }
}
