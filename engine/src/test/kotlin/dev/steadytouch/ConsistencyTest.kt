package dev.steadytouch

import kotlin.test.*

class ConsistencyTest {
    private val words get()=LiveSessionTest.dictionary
    private fun replay(text:String,seed:Int):String {
        val random=kotlin.random.Random(seed)
        var time=0L
        val contacts=text.map { c ->
            time+=random.nextLong(25,95+seed*12L)
            val down=time
            time+=random.nextLong(45,125)
            Contact(c,centers[c]?.let {
                val point=it+Point(random.nextDouble(-.33,.33),random.nextDouble(-.29,.29))
                Tap(c,down,time,List(3){point})
            })
        }
        return replayContacts(contacts,starter,Options(),words,unified=true).output
    }

    @Test fun consistency() {
        for((raw,target) in listOf(
            "typing wwoorrld" to "typing world",
            "typing wwprrld" to "typing world",
            "typing wooorlkld" to "typing world",
            "typing wwoorrlldd" to "typing world",
            "typing oowwrld" to "typing world",
            "typing wworrldd" to "typing world",
            "the atlas is open. find the wwprrl " to "the atlas is open. find the world ",
            "the wworrll is here. open the atlas" to "the world is here. open the atlas",
            "the wworrll is here. open the office" to "the work is here. open the office",
            "the flight is late. find the airpprt " to "the flight is late. find the airport ",
            "the libbraey is near the book" to "the library is near the book",
            "the cooffwe is near the cafe" to "the coffee is near the cafe"
        )) {
            val outputs=(1..10).map { replay(raw,it) }
            assertEquals(10,outputs.count { it==target },"$raw generated ${outputs.distinct()}")
        }
    }

    @Test fun protectLiteralsAndUndo() {
        for(text in listOf("typing would","the work is here. open the atlas",
            "the world is here. open the office","coffee book meeting","very very good")) {
            for(seed in 1..10) assertEquals(text,replay(text,seed),"$text $seed")
        }
        val session=LiveSession()
        session.reject("the wworrll")
        assertEquals("the wworrll",session.boundary("the wworrll",words,true))
        assertEquals("the wworrll atlas",session.update("the wworrll atlas",emptyList(),words,true))
        assertNull(BurstVariants.compact("soooo",words))
        assertNull(BurstVariants.compact("committee",words))
    }

    @Test fun multipleUncertainWordsAndLaterEvidence() {
        val ctx=SentenceContext()
        ctx.evaluate("the wworrll",words,true,0,"wworrll")
        ctx.evaluate("the wworrll and the cooffwe",words,true,0,"cooffwe")
        val text="the wworrll and the cooffwe. atlas cafe"
        assertEquals("the world and the coffee. atlas cafe",ctx.evaluate(text,words,false,0))
    }

    @Test fun unseenMixedErrors() {
        val random=kotlin.random.Random(6477)
        val sample=java.io.File("../app/src/main/assets/english.txt").useLines { lines ->
            lines.map { it.substringBefore(' ') }.filter { w ->
                w.length in 5..9 && w.all { it in 'a'..'z' } && w.toSet().size>=4
            }.drop(2500).take(300).toList()
        }
        var clean=0
        var exact=0
        var worse=0
        var edits=0
        for((n,w) in sample.withIndex()) {
            val seed=1+n%10
            if(replay(w,seed)!=w) clean++
            val positions=w.indices.shuffled(random)
            val i=positions.first()
            val slip=words.neighbors(w[i]).sorted().random(random)
            val noisy=buildString {
                w.forEachIndexed { j,c ->
                    append(if(j==i) slip else c)
                    if(j==positions[1] || j==positions[2]) append(c)
                }
            }
            val remaining=editDistance(w,replay(noisy,seed))
            if(remaining==0) exact++
            if(remaining>editDistance(w,noisy)) worse++
            edits+=remaining
        }
        println("mixed300 cleanChanged=$clean exact=$exact worse=$worse edits=$edits")
        assertEquals(300,sample.size)
        assertTrue(edits<sample.size*3)
    }
}
