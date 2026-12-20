package dev.steadytouch

import kotlin.test.*
import kotlin.random.Random

class SentenceWindowTest {
    private val words get()=LiveSessionTest.dictionary
    private fun replay(text:String,seed:Int):String {
        val random=Random(782+seed)
        var time=0L
        val taps=text.map { c ->
            time+=if(seed==0) 77 else random.nextLong(30,160)
            val down=time
            time+=if(seed==0) 73 else random.nextLong(38,124)
            Contact(c,centers[c]?.let {
                val p=if(seed==0) it else it+Point(random.nextDouble(-.31,.31),random.nextDouble(-.29,.29))
                Tap(c,down,time,List(3){p})
            })
        }
        return replayContacts(taps,starter,Options(),words,unified=true).output
    }
    @Test fun reconsiderOnlyOwnedWords() {
        assertTrue(ContextCounts.available)
        val window=SentenceWindow {emptyList()}
        val prefix="can you meet me inn"
        assertEquals(prefix,window.revise(prefix,"inn",words,0,true))
        assertEquals("$prefix the",window.revise("$prefix the",null,words,0,false))
        assertEquals("can you meet me in the",window.revise("$prefix the","the",words,0,true))
        window.reset()
        assertEquals("$prefix the",window.revise("$prefix the","the",words,0,true))
        window.revise(prefix,"inn",words,0,true)
        assertEquals("$prefix the",window.revise("$prefix the","the",words,prefix.length,true))
        val saved=SentenceWindow { listOf("inn") }
        saved.revise(prefix,"inn",words,0,true)
        assertEquals("$prefix the",saved.revise("$prefix the","the",words,0,true))
        val live=LiveSession()
        live.reject(prefix)
        assertEquals("$prefix the",live.boundary("$prefix the",words,true))
        for(s in listOf("at the inn the food is good ","im the owner ","the book is at the inn ","i cannot meet you today ")) {
            assertEquals(s,replay(s,0))
        }
    }
    @Test fun restoreFromDistantCue() {
        val window=SentenceWindow { emptyList() }
        val word="bok"
        assertEquals(word,window.revise(word,word,words,0,true))
        val left="bok beside my chair for someone else to "
        assertEquals(left+"sit",window.revise(left+"sit",null,words,0,false))
        assertEquals("book beside my chair for someone else to read",
            window.revise(left+"read",null,words,0,false))
        window.reset()
        window.revise(word,word,words,0,true)
        val active="bok here. this is closed. now read"
        assertEquals("book here. this is closed. now read",window.revise(active,null,words,0,false))
        window.reset()
        window.revise(word,word,words,0,true)
        val expired="bok here. this is closed.\n\nnow read"
        assertEquals(expired,window.revise(expired,null,words,0,false))
    }

    @Test fun countersAreAggregate() {
        val stats=PracticeStats()
        stats.rankRequest(false)
        stats.rankRequest(true)
        stats.rankAlternative()
        stats.revision("a bok here","a book here")
        stats.revision("a book her","a book here")
        assertEquals("context earlier=1 requested=2 skipped=1 selected=1",stats.contextReport())
    }
    @Test fun simultaneousAlternatives() {
        var requests=listOf<String>()
        val ctx=SentenceContext(SentenceVerifier { options,_ -> requests=options })
        ctx.evaluate("see the worl",words,true,0)
        ctx.evaluate("see the worl and the boik",words,true,0)
        assertTrue(requests.size in 3..5)
        assertEquals("see the worl and the boik",requests.first())
        assertTrue(requests.any { "worl " !in it && "boik" !in it })
    }
    @Test fun freshPhrases() {
        assertEquals(!java.lang.Boolean.getBoolean("context.ablation"), ContextCounts.available)
        val targets=listOf(
            "are you going to pick up the children after lunch",
            "the weather was beautiful during our weekend away",
            "my sister forgot to bring her keys to the restaurant",
            "would you like another glass of orange juice",
            "please remember to turn off the lights on your way out",
            "i have already booked an appointment for tomorrow",
            "she put her umbrella beside the front door",
            "we should ask the manager about the new schedule",
            "could you check the address before leaving home",
            "where did you put the tickets for the concert",
            "he brought some chocolate and biscuits for the children",
            "they have been waiting for the bus since morning",
            "please close the curtains before going to bed",
            "the package arrived yesterday while everyone was away",
            "i cannot find my wallet anywhere in the apartment"
        )
        for(noise in 0..2) {
            var errors=0; var raw=0; var exact=0; var worse=0
            for((i,goal) in targets.withIndex()) repeat(6) { n ->
                val r=Random(77333+i*101+n)
                val sample=goal.split(" ").joinToString(" ") { word ->
                    if(noise==0 || word.length<=2 || (noise==1 && word.length<5)) word
                    else {
                        val j=r.nextInt(1,word.length)
                        val k=word[j]
                        when(if(noise==1) 0 else r.nextInt(3)) {
                            0 -> word.removeRange(j,j+1)
                            1 -> word.take(j)+k.toString().repeat(2)+word.drop(j)
                            else -> word.replaceRange(j,j+1,words.neighbors(k).sorted().random(r).toString())
                        }
                    }
                }
                val result=replay("$sample ",n).trimEnd()
                val e=editDistance(result,goal)
                if(noise==0 && e>0) println("clean #$i/$n $result")
                val d=editDistance(sample,goal)
                errors+=e; raw+=d
                if(e==0) exact++
                if(e>d) worse++
            }
            println("fresh mode=$noise raw=$raw errors=$errors exact=$exact worse=$worse")
            if(noise==0) assertEquals(0,errors)
            if(ContextCounts.available && noise==1) assertTrue(errors<=225)
            if(ContextCounts.available && noise==2) assertTrue(errors<=257 && worse==0)
        }
    }

    @Test fun mixedSentences() {
        val meeting="can you meet me in the meeting"
        val examples=listOf(
            "caan yoiu meeet mee inn tje meeetinng" to meeting,
            "can you meey me in the meetimg" to meeting,
            "can yoi mert ne im tge meeying" to meeting,
            "caan yyou mweett me inn tthe meettingg" to meeting,
            "can you mee me in the meetin " to "$meeting ",
            "the librry is just across the street from the school " to "the library is just across the street from the school ",
            "he left the bok near the window before he started to read " to "he left the book near the window before he started to read ",
            "please brimg the coffe to the officce " to "please bring the coffee to the office ",
            "we shoukd wait outsude the statiin " to "we should wait outside the station ",
            "i need to finsh the repirt before the deadlone " to "i need to finish the report before the deadline ",
            "the phine is on the tabke in the kitcgen " to "the phone is on the table in the kitchen ",
            "could yoi send ne the addres for the partu " to "could you send me the address for the party "
        )
        var errors=0;var exact=0;var worse=0
        for((input,goal) in examples) repeat(6) { seed ->
            val result=replay(input,seed)
            if(seed==0) println("$input -> $result")
            val n=editDistance(result,goal)
            errors+=n
            if(n==0) exact++
            if(n>editDistance(input,goal)) worse++
        }
        println("mixed edits=$errors exact=$exact worse=$worse")
        var clean=0
        for(s in (examples.map { it.second } + listOf("the meat is on the table ", "please meet me in the morning ",
            "can you meet me in the meeting ", "i cannot come to the meeting ", "kal milte hai ", "very very good ")).distinct()) repeat(6) {
            val result=replay(s,it)
            if(result!=s) { clean++; if(it==0) println("changed $s -> $result") }
        }
        println("clean changes=$clean")
        assertTrue(exact>=65 && errors<=9)
        assertEquals(0,worse)
        assertEquals(0,clean)
    }
}
