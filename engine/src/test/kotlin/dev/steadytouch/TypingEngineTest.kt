package dev.steadytouch

import java.io.File
import kotlin.test.*

class TypingEngineTest {
    private val words by lazy { File("../app/src/main/assets/english.txt").useLines { Words(it) } }
    private fun tap(k:Char,start:Long,dx:Double=0.0,duration:Long=36)=
        Tap(k,start,start+duration,List(3){centers.getValue(k)+Point(dx,0.0)})
    private fun line(text:String,step:Long=280,dx:Double=0.0)=text.mapIndexed { i,k ->
        Contact(k,if(k==' ') null else tap(k,i*step,dx))
    }
    private fun run(input:List<Contact>,opts:Options=Options())=
        replayContacts(input,starter,opts,words,unified=true).output

    @Test fun coldStartAndDenseRuns() {
        for(n in 3..10) {
            assertEquals("m",run(line("m".repeat(n),82)))
            val edge=List(n) { i ->
                val k=if(i%2==0) 'm' else 'n'
                Contact(k,tap(k,i*73L,if(k=='m') -.4 else .4))
            }
            assertEquals("m",run(edge))
        }
        assertEquals("mnmn",run(line("mnmn",82)))
        assertEquals("coffee",run(line("coffee",90)))
        assertEquals("meet me",run(line("meet me",90)))
        assertEquals("xzxz",run(line("xzxz",80)))
    }
    @Test fun learnedBiasAndWordBoundary() {
        val session=Trial(starter,Options(),words,true)
        assertNull(session.preview)
        session.submit(line(session.prompts.first(),dx=-.31))
        assertTrue(assertNotNull(session.preview).offset('x').x<-.1)
        assertNull(session.candidate)
        assertEquals("x",session.live(listOf(Contact('z',tap('z',0,.49)))).output)
        assertEquals("next exam ",run(line("nezt ezzam ")))
        assertEquals("vxnp ",run(line("vxnp ")))
        assertEquals("kal milte hai ",run(line("kal milte hai ")))
    }
    @Test fun resetAndBypass() {
        val d=TypingEngine(starter)
        val first=tap('q',0)
        assertIs<Decision.Keep>(d.decide(first))
        assertIs<Decision.Suppress>(d.decide(tap('q',50)))
        d.boundary()
        assertIs<Decision.Keep>(d.decide(tap('q',100)))
        assertIs<Decision.Keep>(d.decide(tap('q',150),.93))
        assertIs<Decision.Keep>(d.decide(tap('q',200)))
        assertIs<Decision.Keep>(d.decide(tap('q',250).copy(overlap=true)))
        assertIs<Decision.Keep>(d.decide(first.copy(points=emptyList())))
        assertNull(d.revision)
        assertNull(d.feedback)
        for(options in listOf(Options(strength=0),Options(false,false),Options(repeats=false)))
            assertEquals("mmmm",run(line("mmmm",75),options))
        assertIs<Decision.Keep>(TypingEngine(null).decide(first))
        assertIs<Decision.Keep>(TypingEngine(starter,models=null).decide(first))
    }
    @Test fun noUnownedRewrite() {
        val decoder=TypingEngine(starter)
        repeat(40) { i ->
            val k=if(i%2==0) 's' else 'a'
            decoder.decide(tap(k,i*85L,if(k=='s') -.44 else .44),owned=null)
            assertNull(decoder.revision)
        }
    }
}
