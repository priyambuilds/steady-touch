package dev.steadytouch

import kotlin.test.*

class LandingsTest {
    private fun tap(dx:Double)=Tap('g',100,150,List(3){centers.getValue('g')+Point(dx,0.0)})
    @Test fun personalAndTransient(){
        val baseline=Landings().estimate(tap(.38)).getValue('h')
        val fit=Landings(starter.copy(bias=Point(.23,0.0)))
        assertTrue(fit.estimate(tap(.38)).getValue('h')<baseline)
        val drift=Landings()
        repeat(7){drift.estimate(tap(.30).copy(down=it*300L,up=it*300L+50))}
        assertTrue(drift.estimate(tap(.38).copy(down=2100,up=2200)).getValue('h')<baseline)
        drift.clear()
        assertEquals(baseline,drift.estimate(tap(.38)).getValue('h'))
    }
    @Test fun edge(){
        val map=Landings()
        val center=map.estimate(tap(0.0))
        val edge=map.estimate(tap(.49))
        assertEquals(1.0,edge.values.sum(),1e-8)
        assertTrue(edge.getValue('h')>center.getValue('h')+.25)
        assertTrue(map.estimate(tap(Double.NaN)).isEmpty())
        assertTrue(map.estimate(tap(.2).copy(overlap=true)).isEmpty())
    }
    @Test fun keepAcrossReview(){
        val track=SentenceTrack()
        track.push('g',tap(.49),0.0,"g")
        track.push(' ',null,0.0,"g ")
        val old=assertNotNull(track.freeze("g "))
        assertTrue(old.spans.single().landings.single().isNotEmpty())
        track.revised(old,"g more ")
        val updated=assertNotNull(track.freeze("g more "))
        assertEquals(old.spans.single(),updated.spans.first())
        assertTrue(updated.spans.last().landings.isEmpty())
        track.reset()
        assertNull(track.freeze("g more "))
    }
}
