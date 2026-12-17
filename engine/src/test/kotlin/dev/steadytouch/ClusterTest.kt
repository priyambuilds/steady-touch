package dev.steadytouch

import java.io.File
import kotlin.test.*

class ClusterTest {
    private fun tap(k:Char,time:Long,dx:Double=0.0,dy:Double=0.0) =
        Tap(k,time,time+106,List(3){centers.getValue(k)+Point(dx,dy)})
    @Test fun crossBoundaryAndReturn() {
        val d=Decoder(starter)
        assertIs<Decision.Keep>(d.decide(tap('m',0,-.39)))
        assertEquals(Decision.Suppress,d.decide(tap('n',180,.4)))
        assertEquals(Decision.Suppress,d.decide(tap('m',370,-.32)))
        assertEquals(Decision.Suppress,d.decide(tap('n',590,.36)))
        assertIs<Decision.Keep>(d.decide(tap('e',760)))
    }
    @Test fun verticalBoundary() {
        val d=Decoder(starter)
        d.decide(tap('e',0,.22,.4))
        assertEquals(Decision.Suppress,d.decide(tap('d',160,-.24,-.4)))
    }
    @Test fun adjacentCentersAreDistinct() {
        val d=Decoder(starter)
        "nmnmrewqwerdfg".forEachIndexed { i,c -> assertIs<Decision.Keep>(d.decide(tap(c,i*140L))) }
    }
    @Test fun noMergingAfterPauseOrMotion() {
        for((gap,risk) in listOf(350L to 0.0, 50L to .64)) {
            val d=Decoder(starter)
            d.decide(tap('m',0,-.42))
            assertIs<Decision.Keep>(d.decide(tap('n',106+gap,.4),risk))
        }
    }
    @Test fun modeledTiming() {
        val d=Decoder(starter.copy(window=65))
        val decisions=List(6){d.decide(tap('m',it*207L,if(it%2==0) .095 else -.095),likelyDouble=false)}
        assertEquals(5,decisions.count { it==Decision.Suppress })
    }
    @Test fun wordContext() {
        val words=File("../app/src/main/assets/english.txt").useLines { Words(it) }
        val d=Decoder(starter)
        d.decide(tap('e',0))
        assertIs<Decision.Keep>(d.decide(tap('e',180),likelyDouble=words.likelyDouble("me",'e')))
        assertEquals("hello",words.suggestion("heklklo"))
        assertEquals("world",words.suggestion("woprlkd"))
        assertNull(words.suggestion("happy"))
    }
}
