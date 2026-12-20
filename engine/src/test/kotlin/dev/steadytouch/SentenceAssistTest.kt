package dev.steadytouch

import kotlin.test.*
import java.io.File

class SentenceAssistTest {
    private val words by lazy { File("../app/src/main/assets/english.txt").useLines { Words(it) } }
    private fun typing(text:String,step:Long,options:Options=Options()):String {
        val taps=text.mapIndexed { i,k ->
            val t=i*step
            Contact(k,if(k==' ') null else Tap(k,t,t+65,List(3){centers.getValue(k)}))
        }
        return replayContacts(taps,starter,options,words,unified=true).output
    }
    @Test fun quickAndSlow() {
        assertEquals("u",typing("yuouu",125))
        assertEquals("u",typing("yuouu",188))
        assertEquals("yuouu",typing("yuouu",410))
        assertEquals("yuouu",typing("yuouu",120,Options(repeats=false)))
        assertEquals("you",typing("you",110))
        assertEquals("asdss",typing("asdss",125)) // Known prefix gets protection.
        assertEquals("g",typing("fghgg",125))
        assertEquals("mnmnmn",typing("mnmnmn",125))
        assertEquals("youuu",typing("youuu",125,Options(repeats=false)))
        assertEquals("coffee",typing("coffee",120))
    }
    @Test fun unevenBurst() {
        val times=listOf(0L,120L,380L,505L,640L)
        val events="yuouu".mapIndexed { i,k ->
            Contact(k,Tap(k,times[i],times[i]+65,List(3){centers.getValue(k)}))
        }
        assertEquals("u",replayContacts(events,starter,Options(),words,unified=true).output)
        assertEquals("yuouu",typing("yuouu",218))
    }
    @Test fun shortAndLong() {
        assertEquals("can you please help me ",typing("can you please help ne ",300))
        assertEquals("can you please help me with this",SentenceAssist.propose("can you please hrlp ne with this",words))
        assertEquals("could you help me today",SentenceAssist.propose("could you hlp me today",words))
        assertEquals("today i will reach home soon",SentenceAssist.propose("today i will re",words))
        assertEquals("help me",SentenceAssist.label("can you hrlp ne today","can you help me today"))
        assertNull(SentenceAssist.onSpace("help us",words,true))
        assertNull(SentenceAssist.propose("help me",words))
        assertNull(SentenceAssist.propose("kal milte hai",words))
        assertNull(SentenceAssist.propose("123456",words))
    }
    @Test fun retainAndLimit() {
        val b=WordBuffer(sentence=true)
        "can you help me today".forEach(b::append)
        assertEquals("can you help me today",b.text)
        b.replace("can you help me tomorrow ")
        assertTrue(b.eligible)
        assertEquals(b.text.length,b.evidence().size)
        b.append('@')
        assertTrue(b.text.isEmpty())
        assertFalse(b.eligible)
        assertFalse(SentenceAssist.supported(List(13){"me"}.joinToString(" ")))
        assertFalse(SentenceAssist.supported("x".repeat(21)))
    }
}
