package dev.steadytouch

import kotlin.test.*

class ComparisonTest {
    @Test fun noPromptLeakOrMotionDifferenceAtRest() {
        val c=Comparison(starter,Options(),LiveSessionTest.dictionary)
        for((i,k) in "owrld".withIndex()) c.push(Contact(k,Tap(k,i*220L,i*220L+78,List(3){centers.getValue(k)})))
        val s=c.score("world")
        assertEquals("world",s.assisted)
        assertEquals(0,s.finalEdits)
        assertEquals(2,s.rawEdits)
        assertEquals(s.assisted,s.noMotion)
        assertEquals(s.assisted,c.score("banana").assisted)
        assertEquals(s.standard,s.assisted)
        c.undo()
        assertEquals("owrl",c.raw)
    }
    @Test fun boundedExercise() {
        val c=Comparison(starter,Options(),null)
        repeat(140){c.push(Contact(' ',null))}
        assertEquals(128,c.size)
        repeat(140){c.undo()}
        assertEquals(0,c.size)
    }
}
