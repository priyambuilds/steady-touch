package dev.steadytouch
import kotlin.test.*
class ParagraphLanguageTest{
    @Test fun closedChoice(){
        val c=ParagraphLanguage.propose("see you soon.\nthey is going home",emptySet())!!
        assertNull(c.accept(c.literal));assertNull(c.accept("unexpected text"))
        assertEquals("see you soon.\nthey are going home",c.accept(c.alternate)?.text)
    }
    @Test fun safe(){
        for(s in listOf("she has time","they is not here","kal we is going","we is here at 5","we is late\n\nwe are home","if he were here"))
            assertNull(ParagraphLanguage.propose(s,emptySet()))
        assertNull(ParagraphLanguage.propose("he have time",setOf("time")))
    }
}
