package dev.steadytouch
import kotlin.test.*
class SessionVocabularyTest{
    @Test fun onlyChangedSpelling(){
        val s=SessionVocabulary()
        s.rejected("send zoya home","send zoey home")
        s.rejected("bluebook","blue book")
        assertEquals(listOf("zoya"),s.entries())
        s.clear()
        assertTrue(s.entries().isEmpty())
    }
    @Test fun bounded(){
        val s=SessionVocabulary()
        for(c in 'a'..'z')s.rejected("nam$c","name")
        assertEquals(16,s.entries().size)
    }
}
