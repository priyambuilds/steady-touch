package dev.steadytouch

import java.io.File
import kotlin.test.*

class LiveSessionTest {
    private val words get()=dictionary
    companion object {
        val dictionary by lazy { File("../app/src/main/assets/english.txt").useLines { Words(it) } }
    }
    private fun type(s:String,opts:Options=Options()):String {
        val input=s.mapIndexed { i,c ->
            val time=i*320L
            Contact(c,if(c==' ') null else Tap(c,time,time+75,List(3){ centers.getValue(c) }))
        }
        return replayContacts(input,starter,opts,words,unified=true).output
    }
    @Test fun beforeSpace() {
        for((raw,want) in listOf("hekp" to "help","nezt" to "next","pleqse" to "please",
            "can you please help ne" to "can you please help me",
            "can you please help ne with my nezt" to "can you please help me with my next",
            "help next" to "help next","help need" to "help need"))
            assertEquals(want,type(raw),raw)
    }
    @Test fun clean() {
        for(s in listOf("meet me","coffee book cool","today i will re","help us","kal milte hai",
            "priyam","achha","you","cooooool","mnmn","yes please","please help me","help never","smile"))
            assertEquals(s,type(s),s)
    }
    @Test fun contextAndUndo() {
        val live=LiveSession()
        assertEquals("can you please help me",live.update("can you please hrlp ne",emptyList(),words,true))
        assertEquals("help me",live.update("hlp me",emptyList(),words,true))
        live.reject("help ne")
        assertEquals("help ne",live.boundary("help ne",words,true))
        assertEquals("help ne today",live.update("help ne today",emptyList(),words,true))
        assertEquals("nezt",type("nezt",Options(aim=false)))
    }
    @Test fun sentencePriorsAndCombinedEdits() {
        assertTrue("reach" in Language.expected(listOf("today","i","will")))
        assertTrue("home" in Language.expected(listOf("called","home","then","called")))
        assertEquals("can you please help me",type("can youu pleqse hellp ne"))
        assertEquals("today i will reach",type("today i will rezch"))
        assertEquals("will read",type("will read"))
        assertEquals("help me",type("hellp ne"))
        assertEquals("hello there",type("hello there"))
    }
    @Test fun physicalPathsCanRescueIncompletePrefixes() {
        val session=LiveSession()
        val little=Words(sequenceOf("hello 300","help 350"))
        assertEquals("hek",session.update("hek",emptyList(),little,true))
        assertEquals("hel",session.update("hel",emptyList(),little,true))
        assertEquals("hell",session.update("hekl",listOf(PhysicalPath("hell",.1)),little,true))
        assertEquals("hello",session.update("heklo",emptyList(),little,true))
        assertEquals("heklo",session.source("hello"))
        session.reset()
        assertEquals("hello",session.source("hello"))
    }
    @Test fun evidenceSurvivesEarlierEdits() {
        val b=WordBuffer(true)
        "hlp me".forEach { b.append(it,centers[it]) }
        b.replace("help me")
        assertEquals(centers['m'],b.evidence()[5])
        assertNull(b.evidence()[1])
    }
}
