package dev.steadytouch
import kotlin.test.*
class PracticeReplayTest{
    @Test fun boundedAndClearable(){
        val r=PracticeReplay()
        repeat(90){r.add("a".repeat(70),it.toString())}
        r.add("a".repeat(70),"89")
        assertEquals(40,r.snapshot().size)
        assertEquals("50",r.snapshot().first().result)
        assertEquals(64,r.snapshot().last().taps.length)
        r.clear()
        assertTrue(r.snapshot().isEmpty())
    }
}
