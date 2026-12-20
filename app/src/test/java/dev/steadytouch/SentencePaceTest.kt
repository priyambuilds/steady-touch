package dev.steadytouch
import kotlin.test.*
class SentencePaceTest{
    @Test fun timing(){
        val p=SentencePace()
        listOf(0L,600,1200,1230,1830,2430,8000).forEach(p::observe)
        assertEquals(1550L,p.delay)
        p.reset()
        assertEquals(780L,p.delay)
        repeat(12){p.observe(it*120L)}
        assertEquals(650L,p.delay)
    }
    @Test fun repairsKeepCase(){
        val c=SentenceCase()
        c.record("",true)
        c.record("worl. ",true)
        assertEquals("World. Hello",c.render("world. hello"))
        c.record("world. ",false)
        assertEquals("World. hello",c.render("world. hello"))
        c.clear()
        assertEquals("world",c.render("world"))
    }
}
