package dev.steadytouch

import kotlin.test.*

class PhraseTest {
    @Test fun noisyKeys() {
        assertEquals("meet me",PhraseRescue.suggest("nnn.nrsstr nnnee").firstOrNull())
        assertEquals("meet me",PhraseRescue.suggest("nnn.nrsstr nnne").firstOrNull())
    }
    @Test fun collapsedPair() {
        val buffer=WordBuffer()
        "n.nrstr ne".forEach(buffer::append)
        assertEquals("meet me",PhraseRescue.suggest(buffer.text).firstOrNull())
        buffer.append(' ')
        assertFalse(buffer.eligible)
        assertEquals("",buffer.text)
    }
    @Test fun otherPhrases() {
        assertEquals("good morning",PhraseRescue.suggest("goood morming").firstOrNull())
        assertEquals("hello world",PhraseRescue.suggest("helllo wprld").firstOrNull())
        assertEquals("thank you",PhraseRescue.suggest("thsnk ypu").firstOrNull())
    }
    @Test fun abstain() {
        for(raw in listOf("meet me","hello world","12345 me","abcdef ghijk","hi","hi there","a@b.com test"))
            assertTrue(PhraseRescue.suggest(raw).isEmpty(),raw)
    }
}
