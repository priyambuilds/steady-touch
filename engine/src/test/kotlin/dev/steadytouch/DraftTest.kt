package dev.steadytouch
import kotlin.test.*
class DraftTest {
    @Test fun splitKeepsNeighbors(){
        val t=SentenceTrack()
        val s=SentenceTrack.Snapshot("one bluebook here",listOf(
            SentenceTrack.Span("onne","one",emptyList()),SentenceTrack.Span("bluebook","bluebook",emptyList()),
            SentenceTrack.Span("heere","here",emptyList())),"","")
        t.revised(s,"one blue book here")
        t.push(' ',null,0.0,"one blue book here ")
        assertEquals(listOf("onne","blue","book","heere"),t.freeze("one blue book here ")!!.spans.map{it.taps})
    }
    @Test fun longDraft(){
        assertTrue(Composition.supported("the train is coming. ".repeat(40)))
        assertFalse(Composition.supported("the train is coming. ".repeat(60)))
    }
}
