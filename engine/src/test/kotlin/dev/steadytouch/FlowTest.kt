package dev.steadytouch
import kotlin.test.*
class FlowTest {
    private fun snap(s:String)=SentenceTrack.Snapshot(s,s.trim().split(" ").map{SentenceTrack.Span(it,it,emptyList())},"",s.takeLastWhile{it==' '})
    @Test fun ledger(){
        val ledger=DraftLedger()
        val first=ledger.update(snap("send teh file"))
        val amended=ledger.update(snap("send the file"),true)
        assertEquals(first.spans[1].origins,amended.spans[1].origins)
        assertEquals(first.spans[2].revision,amended.spans[2].revision)
        val split=ledger.update(snap("send the fi le"),true)
        assertEquals(split.spans[2].origins,split.spans[3].origins)
        ledger.clear()
        assertTrue(ledger.view().spans.isEmpty())
    }
    @Test fun append(){
        val p=PauseRepair("the book ",setOf(RepairKind.GROUP),1,2)
        val raw="the boook "
        assertEquals("the book is",AppendReview.merge(raw,raw+"is",p)?.text)
        assertNull(AppendReview.merge(raw,raw+"\n\nnew",p))
        assertNull(AppendReview.merge(raw,"a boook is",p))
        assertNull(AppendReview.merge(raw,raw+"is",p.copy(text="the boot ")))
    }
    @Test fun modelParity(){
        val input="please briing thhe boook"
        val row=FlowModel.logits(input)!![9]
        assertEquals(10.693605f,row[10],.001f)
        assertEquals(-.9899613f,row[29],.001f)
        assertNull(FlowModel.decode("a".repeat(193)))
        assertNotNull(FlowModel.decode(input))
    }
    @Test fun delayedEcho(){
        val words=Words(sequenceOf("ticket 100","picket 110"))
        fun review(text:String):ParagraphReview.Plan?{
            val s=snap(text)
            return ParagraphReview.plan(s,DraftLedger().update(s),words,emptySet())
        }
        assertTrue(review("tickket for the ticket ")!!.direct)
        assertNull(review("tickket for the picket "))
        assertNull(review("ticket for the picket "))
    }
    @Test fun confirmedSpellings(){
        val s=snap("hello zellla ")
        val words=Words(emptySequence())
        assertNull(PersonalReview.find(s,emptyList(),words))
        assertEquals("hello zella ",PersonalReview.find(s,listOf("zella"),words)?.text)
        assertNull(PersonalReview.find(s,listOf("zella"),Words(sequenceOf("zellla 10"))))
        assertNull(PersonalReview.find(snap("hello zellla"),listOf("zella"),words))
    }
    @Test fun articles(){
        fun result(s:String)=ParagraphLanguage.propose(s,emptySet())?.result
        assertEquals("bring an apple.",result("bring a apple."))
        assertNull(result("bring a apple"))
        assertNull(result("bring a uniform."))
        assertNull(result("do not bring a apple."))
        assertEquals("we depend on the weather.",result("we depend of the weather."))
    }
    @Test fun restoreGroups(){
        val h=ReviewHistory()
        h.record("boook ","book ")
        h.record("book heere ","book here ")
        assertEquals("book heere now",h.previous("book here now"))
        assertEquals("boook heere now",h.restored("book here now","book heere now"))
        assertNull(h.previous("book \n\nother"))
        assertNull(h.previous("look here"))
        assertFalse(ReviewSafety.allows("do not go","do now go",emptySet()))
        assertFalse(ReviewSafety.allows("pay ten","pay two",emptySet()))
        assertFalse(ReviewSafety.allows("hello zella","hello bella",setOf("zella")))
    }
    @Test fun assistanceHysteresis(){
        val load=ReviewLoad()
        repeat(4){load.observe(it*200L,false,.65)}
        assertTrue(load.elevated)
        load.observe(900,false,Double.NaN)
        assertTrue(load.elevated)
        repeat(6){load.observe(1200+it*180L,false,0.0)}
        assertFalse(load.elevated)
        repeat(8){load.observe(3000+it*40L,false,0.0)}
        assertTrue(load.elevated)
        load.observe(9000,false,0.0)
        assertFalse(load.elevated)
    }
    @Test fun codeSwitch(){
        val s=snap("kal jaaana please jaana ")
        assertEquals("kal jaana please jaana ",MixedWriting.review(s,emptySet())?.text)
        assertNull(MixedWriting.review(s,setOf("jaaana")))
        assertNull(MixedWriting.review(snap("kal jaaana please "),emptySet()))
        assertFalse(MixedWriting.active(snap("please call tomorrow ")))
        assertFalse(Composition.supported("kal मिलते हैं"))
    }
    @Test fun originalContactsAreNotReplacedByGuesses(){
        val s=snap("she took the boook ")
        val t=SentenceTrack()
        t.revised(s,"she took the book ",true)
        val new=t.freeze("she took the book ")!!
        assertEquals("boook",new.spans.last().original)
        assertEquals("book",new.spans.last().visible)
    }
    @Test fun ambiguousEarlyModelVote(){
        val words=LiveSessionTest.dictionary
        for((cue,answer) in listOf("atlas" to "world","office" to "work")){
            val ctx=SentenceContext(SentenceVerifier { options,done->
                done(options.firstOrNull{"world" in it})
            })
            ctx.evaluate("the worl",words,true,0)
            ctx.evaluate("the worl is",words,true,0)
            assertEquals("the worl is h",ctx.evaluate("the worl is h",words,false,0))
            val input="the worl is here.\nsee it.\nopen the "+cue
            assertEquals(input.replace("worl",answer),ctx.evaluate(input,words,false,0))
        }
    }
}
