package dev.steadytouch

import kotlin.test.*
import java.io.File

class AdaptiveContextTest {
    private val dictionary by lazy { File("../app/src/main/assets/english.txt").useLines { Words(it) } }
    private fun tap(i:Int,k:Char,dx:Double,mode:Int=0)=Tap(k,125L*i,125L*i+70,
        List(3) { centers.getValue(k)+Point(dx,0.0) },posture=mode)
    @Test fun driftByPostureAndPause() {
        val a=AdaptiveContext()
        repeat(18) { a.observe(tap(it,"ak"[it%2],.24,2),starter,0.0) }
        assertTrue(a.shift.x>.07)
        a.observe(tap(18,'q',-.2,3),starter,0.0)
        assertEquals(0.0,a.shift.x)
        repeat(16) { a.observe(tap(it+19,"te"[it%2],-.2,3),starter,0.0) }
        assertTrue(a.shift.x<-.04)
        a.observe(tap(35,'p',.24,2),starter,0.0)
        assertTrue(a.shift.x>.07)
        a.observe(tap(100,'r',.2,2),starter,0.0)
        assertEquals(0.0,a.shift.x)
    }
    @Test fun unstableToCalm() {
        val a=AdaptiveContext()
        repeat(6){a.observe(tap(it,'j',.1),starter,0.0)}
        assertTrue(a.instability>.55)
        "qwertyuiop".forEachIndexed { i,k -> a.observe(tap(i+6,k,0.0),starter,0.0) }
        assertTrue(a.instability<.05)
    }
    @Test fun noDriftDuringMotion() {
        val a=AdaptiveContext()
        repeat(20) { a.observe(tap(it,'x',.28),starter,.3) }
        assertEquals(0.0,a.shift.x)
    }
    @Test fun boundedLocalChoices() {
        for(s in listOf("Priyam","vxnp 987","kal milte hai","a@b.com","bhai kaha hai","priyam"))
            assertEquals(listOf(s),Language.candidates(s,dictionary))
        val c=Language.candidates("helllo wprld",dictionary)
        assertEquals("helllo wprld",c.first())
        assertContains(c,"hello world")
        assertEquals("bhai kal milte hai", Language.candidates("bhai kall miltee haii",dictionary)[1])
    }
    @Test fun optionalCompletions() {
        assertNull(Language.completion("ka"))
        assertEquals("kal milte hai",Language.completion("kal m"))
        assertEquals("kal milenge",Language.completion("kal m",listOf("kal milenge")))
        assertNull(Language.completion("kal 123"))
        assertEquals("i will reach home soon",Language.completion("i wil"))
    }
    @Test fun physicalPenaltyIsLowerNearEdge() {
        val p=centers.getValue('n')
        assertTrue(Language.penalty("n","m",listOf(p))>Language.penalty("n","m",listOf(p+Point(.49,0.0))))
        val b=WordBuffer()
        b.append('n',p); b.append(' '); b.append('m')
        assertEquals(3,b.evidence().size)
        b.reset()
        assertTrue(b.evidence().isEmpty())
    }
    @Test fun veryFastDoubleAndTriple() {
        val s="cofffeee".mapIndexed { i,k -> Contact(k,Tap(k,i*22L,i*22L+2,List(3){centers.getValue(k)})) }
        assertEquals("coffee",replayContacts(s,starter,Options(),dictionary).output)
    }
}
