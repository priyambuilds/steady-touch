package dev.steadytouch
import java.io.File
import kotlin.test.*

class WordsTest {
    private val lexicon by lazy {
        File("../app/src/main/assets/english.txt").useLines { Words(it) }
    }
    @Test fun neighboringLetters() {
        assertEquals("world",lexicon.correction("wprld"))
        assertEquals("hello",lexicon.correction("hellp"))
        assertEquals("meet",lexicon.correction("neet"))
    }
    @Test fun repeatAndNeighbor() {
        assertEquals("coffee",lexicon.correction("cofffee"))
        assertEquals("coffee",lexicon.correction("cofee"))
        assertEquals("coffee",lexicon.correction("cofffew"))
        assertEquals("meet",lexicon.correction("meeet"))
    }
    @Test fun preserveUncertainty() {
        listOf("good","coffee","aaaaa","hiiii","Mumbai","app42","https://","me","kya").forEach {
            assertNull(lexicon.correction(it),it)
        }
        val tied=Words(sequenceOf("hello 400","jello 400"))
        assertNull(tied.correction("uello"))
    }
    @Test fun stopAtUntrustedBoundary() {
        val b=WordBuffer()
        "test".forEach(b::append)
        assertEquals("test",b.text)
        b.append('@')
        "other".forEach(b::append)
        assertEquals("",b.text)
        b.reset()
        b.append('a')
        assertEquals("a",b.text)
    }
}
