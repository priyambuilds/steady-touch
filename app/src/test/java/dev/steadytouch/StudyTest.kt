package dev.steadytouch
import kotlin.test.*
class StudyTest {
    @Test fun paragraphsFit(){assertTrue(Study.passages.all{it.length<=256 && it.lines().size==3})}
    @Test fun aggregateOnly(){
        val output=Study.summary("meet me","meeet me",2000)
        assertTrue("1 / 7" in output)
        assertFalse("meet" in output)
        assertFalse("Infinity" in Study.summary("abc","a",0))
    }
}
