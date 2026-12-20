package dev.steadytouch

import kotlin.test.*

class V6Test {
    private val words get()=LiveSessionTest.dictionary
    private fun replay(text:String,step:Long=195):String {
        val contacts=text.mapIndexed { i,c ->
            val time=i*step
            Contact(c,centers[c]?.let { point -> Tap(c,time,time+70,List(3){ point }) })
        }
        return replayContacts(contacts,starter,Options(),words,unified=true).output
    }
    @Test fun trainedWeightsMatchTorch() {
        val model=assertNotNull(ContactAlignment.bundled)
        val h=DoubleArray(16)
        assertEquals(.000111215,model.probability(doubleArrayOf(2.0,.54,0.0,0.0,3.0,.38465047,1.0),h),1e-6)
        assertEquals(.94534248,model.probability(doubleArrayOf(.585,0.0,.33787984,1.0,0.0,.39853504,0.0),h),1e-5)
    }
    @Test fun beforeSpace() {
        for(step in listOf(125L,195L,300L)) {
            for(w in listOf("owrld","wrold","woorld","worrld","wprld","wooorrld"))
                assertEquals("world",replay(w,step),"$step $w")
            assertEquals("help me",replay("help mmee",step))
            assertEquals("hello ",replay("hheelllooo ",step))
            for(w in listOf("would","ow","meet","book","hello world","very very","kal milte hai"))
                assertEquals(w,replay(w,step))
        }
    }
    @Test fun twoSentences() {
        for((raw,goal) in listOf(
            "the atlas is open. show the worl " to "the atlas is open. show the world ",
            "the office is open. show the worl " to "the office is open. show the work ",
            "the worl is on the map" to "the world is on the map",
            "the worl is here. open the atlas" to "the world is here. open the atlas",
            "the worl is here. see it. open the atlas" to "the world is here. see it. open the atlas",
            "the worl is here.\nsee it.\nopen the atlas" to "the world is here.\nsee it.\nopen the atlas",
            "the worl is here.\n\nopen the atlas" to "the worl is here.\n\nopen the atlas"
        )) assertEquals(goal,replay(raw),raw)
        val prefix="the geography quiz "+ "is very ".repeat(9)
        assertEquals(prefix+"world ",replay(prefix+"worl "))
    }
    @Test fun contextualNearbyErrors() {
        assertEquals("hello world",replay("hello wprkd"))
        assertEquals("the world is here",replay("the world is here"))
        assertEquals("meet me. help me",replay("meet me. help ne"))
        assertEquals("very very good",replay("very very good"))
        assertEquals("the office is open. show the work ",replay("the office is open. show the worl "))
    }
    @Test fun rawAndFilteredTiming() {
        for(step in listOf(85L,105L,130L,170L,230L,310L)) {
            val wordsToTry=listOf("hello how are yyoouu","hheelllooo hooww aarree yyoouu","help mmee","hheelllooo")
            assertEquals(listOf("hello how are you","hello how are you","help me","hello"),
                wordsToTry.map { replay(it,step) },"interval $step")
        }
    }
    @Test fun staleVerifier() {
        var callback:((String?)->Unit)?=null
        val ctx=SentenceContext(SentenceVerifier { _,done -> callback=done })
        val s="see the worl"
        assertEquals(s,ctx.evaluate(s,words,true,0))
        assertNotNull(callback)
        ctx.reset()
        callback!!("see the world")
        assertEquals("$s a",ctx.evaluate("$s a",words,false,0))
        ctx.evaluate(s,words,true,0)
        callback!!("see the world")
        assertEquals("see the world a",ctx.evaluate("$s a",words,false,0))
    }
}
