package dev.steadytouch

import kotlin.test.*

class ContinuityTest {
    @Test fun preserveMiddle(){
        val before="teh meexng tomorow"
        val original=before.split(' ').map { SentenceTrack.Span(it,it,listOf("alternative")) }
        val old=SentenceTrack.Snapshot(before,original,"","")
        val track=SentenceTrack()
        val updated="the meexng tomorrow"
        track.revised(old,updated,true)
        val spans=assertNotNull(track.freeze(updated)).spans
        assertEquals(original[1],spans[1])
        assertTrue(spans.first().alternatives.isEmpty())
        track.revised(old,updated,false)
        assertTrue(assertNotNull(track.freeze(updated)).spans[1].alternatives.isEmpty())
    }
    @Test fun denseReviewAndReset(){
        val track=SentenceTrack()
        val text="aab ccd eef ggh "
        for((i,c) in text.withIndex()){
            val tap=centers[c]?.let { p->Tap(c,i*150L,i*150L+54,List(3){p}) }
            track.push(c,tap,0.0,text.take(i+1))
        }
        assertTrue(track.needsReview())
        track.reset()
        assertFalse(track.needsReview())
    }
}
