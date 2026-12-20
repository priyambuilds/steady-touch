package dev.steadytouch

import kotlin.random.Random
import kotlin.test.*

class WholeSentenceTest {
    private val words get()=LiveSessionTest.dictionary
    private val development=listOf(
        "can you please help me with the next meeting",
        "please call me when you reach the station",
        "the world is here. open the atlas",
        "i will bring the coffee and the books tomorrow",
        "my train will arrive at the station soon",
        "please send the report to my office today"
    )
    private val evaluation=listOf(
        "could you bring some water to the kitchen",
        "we should leave early for the airport tomorrow",
        "my phone is broken. please send a message",
        "i want to read another chapter before dinner",
        "let us meet outside the library after school",
        "thank you for helping me finish this project",
        "we need fresh bread and milk from the store",
        "the weather is nice enough for a walk",
        "the driver will wait near the main entrance",
        "her friends are playing music in the garden"
    )
    private fun contacts(text:String,seed:Int,mode:Int):List<Contact> {
        val r=Random(seed)
        var time=0L
        val result=mutableListOf<Contact>()
        fun hit(c:Char,extra:Boolean=false) {
            time+=if(extra) r.nextLong(12,115) else r.nextLong(40,235)
            val start=time
            time+=r.nextLong(36,134)
            val point=centers[c]?.plus(Point(r.nextDouble(-.4,.4),r.nextDouble(-.32,.32)))
            result+=Contact(c,point?.let { Tap(c,start,time,List(3){point}) })
        }
        for((n,token) in text.split(' ').withIndex()) {
            if(n>0) when(if(mode==2) r.nextInt(10) else 2) {
                0 -> Unit
                1 -> { hit(' ');hit(' ') }
                else -> hit(' ')
            }
            val w=token.trimEnd('.')
            if(w.isEmpty()) continue
            val i=r.nextInt(w.length)
            val kind=if(mode==0) -1 else if(w.length<3) 0 else r.nextInt(5)
            fun near(c:Char)=words.neighbors(c).sorted().random(r)
            for((j,c) in w.withIndex()) {
                if(j==i && kind==2) continue
                hit(if(j==i && kind==1) near(c) else c)
                if(j==i && kind==0) repeat(r.nextInt(1,4)) { hit(c,true) }
                if(j==i && kind==3) hit(near(c),true)
                if(j==i && kind==4) { hit(near(c),true);hit(c,true) }
                if(mode==2 && r.nextDouble()<.18) hit(if(r.nextBoolean()) c else near(c),true)
            }
            if(token.endsWith('.')) hit('.')
        }
        return result
    }
    private fun measure(lines:List<String>,seeds:Int) {
        for(mode in 0..2) {
            var chars=0; var rawEdits=0; var edits=0; var exact=0; var worse=0
            for((n,s) in lines.withIndex()) repeat(seeds) { run ->
                val taps=contacts(s,911+n*37+run,mode)
                val raw=taps.map { it.key }.joinToString("")
                val out=replayContacts(taps,starter,Options(),words,unified=true).output
                val e=editDistance(s,out)
                val before=editDistance(s,raw)
                if(lines===development && (run==0 || mode==0 && e>0)) println("$raw -> $out")
                chars+=s.length; rawEdits+=before; edits+=e
                if(e==0) exact++
                if(e>before) worse++
            }
            println("mode=$mode samples=${lines.size*seeds} chars=$chars raw=$rawEdits edits=$edits exact=$exact worse=$worse")
            when(mode) {
                0 -> assertTrue(edits<=2)
                1 -> assertTrue(edits*3<rawEdits)
                2 -> assertTrue(edits*2<rawEdits)
            }
        }
    }
    @Test fun recoverSpacingAndRespectUndo() {
        val joint=SentenceRepair()
        joint.repair("please","pleease",words,0)
        joint.repair("please send","sennd",words,0)
        assertEquals("please send book today",joint.repair("please send booktoday","booktoday",words,0))
        joint.clear()
        assertFalse(joint.noisy())
        val stream=ContactStream(starter,Options(),words,unified=true)
        for(c in contacts("the  book",5,0)) stream.push(c)
        assertEquals("the  book",stream.result().output)
        val live=LiveSession()
        live.reject("please send booktoday")
        assertEquals("please send booktoday",live.boundary("please send booktoday",words,true))
    }

    @Test fun unseenJointEvaluation() {
        // New fictional prompts reserved until the algorithm was frozen.
        val unseen=listOf(
            "the post office opens after nine today",
            "keep some rice for my brother tonight",
            "are you coming to dinner on friday",
            "could someone collect the laundry before work",
            "the little dog was sleeping under the chair",
            "do not forget your coat when you leave",
            "i need to buy a new charger for my laptop",
            "we can walk to the lake after breakfast",
            "please save a seat for me at the show",
            "my sister has a piano lesson this afternoon",
            "the blue folder is in the first drawer",
            "meet me by the fountain before the movie",
            "this is the last bus to the city centre",
            "there is enough space for another suitcase",
            "i would like to order a chocolate cake"
        )
        for(mode in 0..2) {
            var old=0; var updated=0; var improved=0; var worse=0; var exact=0;var raw=0
            for((n,s) in unseen.withIndex()) repeat(8) { run ->
                val stream=ContactStream(starter,Options(),words,unified=true)
                val trace=SentenceTrack()
                val events=contacts(s,45988+n*89+run,mode)
                raw+=editDistance(events.map { it.key }.joinToString(""),s)
                for(c in events) {
                    stream.push(c)
                    trace.push(c.key,c.tap,c.motion,stream.result().output,stream.contenders())
                }
                val shown=stream.result().output
                val proposal=trace.freeze(shown)?.let { JointSentence(words).repair(it) }
                val after=proposal?.text ?: shown
                val a=editDistance(shown,s)
                val b=editDistance(after,s)
                old+=a;updated+=b
                if(b==0) exact++
                if(b<a) improved++
                if(b>a) worse++
            }
            println("unseen mode=$mode raw=$raw old=$old remaining=$updated exact=$exact improved=$improved worse=$worse")
            if(mode>0) assertTrue(updated<=old)
        }
    }

    @Test fun jointEvaluation() {
        for(mode in 0..2) {
            var old=0; var updated=0; var improved=0; var worse=0; var exact=0
            for((n,s) in evaluation.withIndex()) repeat(6) { run ->
                val stream=ContactStream(starter,Options(),words,unified=true)
                val trace=SentenceTrack()
                for(c in contacts(s,911+n*37+run,mode)) {
                    stream.push(c)
                    trace.push(c.key,c.tap,c.motion,stream.result().output,stream.contenders())
                }
                val shown=stream.result().output
                val proposal=trace.freeze(shown)?.let { JointSentence(words).repair(it) }
                val after=proposal?.text ?: shown
                val a=editDistance(shown,s)
                val b=editDistance(after,s)
                old+=a;updated+=b
                if(b==0) exact++
                if(b<a) improved++
                if(b>a) { worse++; println("regression $shown -> $after") }
            }
            assertEquals(0,worse)
            assertTrue(updated<=listOf(1,140,345)[mode])
            println("joint mode=$mode old=$old remaining=$updated exact=$exact improved=$improved worse=$worse")
        }
    }

    @Test fun development()=measure(development,4)
    @Test fun evaluation()=measure(evaluation,6)
}
