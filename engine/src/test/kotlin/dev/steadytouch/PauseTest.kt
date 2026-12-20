package dev.steadytouch

import kotlin.test.*

class PauseTest {
    private val words get()=LiveSessionTest.dictionary
    private fun snapshot(text:String):SentenceTrack.Snapshot {
        val trace=SentenceTrack()
        var shown=""
        for((i,c) in text.withIndex()) {
            shown+=c
            val t=centers[c]?.let { pt->Tap(c,i*160L,i*160L+46,List(3){pt}) }
            trace.push(c,t,0.0,shown)
        }
        return assertNotNull(trace.freeze(text))
    }
    @Test fun aSlowRepeatOnlyProtectsItsWord(){
        val text="please send me the reeportbefoore lunch.\ni will briing the coffee"
        val trace=SentenceTrack()
        var time=0L
        for((i,c) in text.withIndex()){
            time+=if(text.take(i+1).endsWith("brii"))600 else 155
            trace.push(c,centers[c]?.let{ pt -> Tap(c,time,time+45,List(3){pt}) },0.0,text.take(i+1))
        }
        val snapshot=assertNotNull(trace.freeze(text))
        assertEquals("please",snapshot.spans.first().visible)
        val repair=assertNotNull(JointSentence(words).repair(snapshot))
        assertEquals("please send me the report before lunch.\ni will briing the coffee",repair.text)
    }
    @Test fun noisyLines(){
        val input="can you meet me in the meeting.\nplease send me the reeportbefore lunch.\ni will briing the coffee"
        val expected="can you meet me in the meeting.\nplease send me the report before lunch.\ni will bring the coffee"
        assertEquals(expected,JointSentence(words).repair(snapshot(input))?.text)
    }
    @Test fun paragraphRepair(){
        val prefix="bring waterrto the reeportbefoore lunch.\n"
        val tail="we will meet at the station. ".repeat(7)+"\nsee you soon"
        val snapshot=snapshot(prefix+tail)
        assertTrue(snapshot.spans.size>25)
        val repair=assertNotNull(JointSentence(words).repair(snapshot))
        assertEquals("bring water to the report before lunch.\n"+tail,repair.text)
        assertNull(JointSentence(words).repair(snapshot(prefix+"\n"+tail)))
    }
    @Test fun heldEvidenceAndMultiEdit() {
        val old=snapshot("bring waterrto the reeportbefoore lunch")
        val next=assertNotNull(JointSentence(words).repair(old))
        assertEquals("bring water to the report before lunch",next.text)
        assertEquals(2,next.changed)
        assertTrue(next.paths>=3)
        assertEquals(5,old.spans.size)
        assertEquals("waterrto",old.spans[1].taps)
        assertTrue(RepairKind.SPACING in next.kinds)
    }
    @Test fun abstainOnProtectedContent() {
        assertNull(JointSentence(words).repair(snapshot("the worl is here.\nsee it.\nopen the ")))
        val engine=JointSentence(words,saved=setOf("waterrto","reeportbefoore"))
        for(s in listOf("bring waterrto the reeportbefoore lunch","the inn is over there",
                "please do not go","meet me in the meeting","kal milte hai","very very good",
                "i will bring the coffee and the books","the book is here","i need the meetin")) {
            assertNull(engine.repair(snapshot(s)),s)
        }
    }
    @Test fun labelEvidenceNeedsRepetition() {
        val fit=ContextFit()
        fit.observe("quick brown","quickbrown")
        assertEquals(Learning(),fit.learned())
        fit.observe("lazy dog","lazydog")
        assertEquals(-1,fit.learned().context[RepairKind.SPACING.ordinal])
        fit.observe("fox jumps","fox jumps")
        assertEquals(1,fit.learned().updates)
    }
    @Test fun epochCancelledOnTouch() {
        val state=ReviewEpoch()
        val tick=state.ticket()
        assertTrue(state.valid(tick))
        state.cancel()
        assertFalse(state.valid(tick))
        assertTrue(state.valid(state.ticket()))
    }
    @Test fun motionOverlapAndReset() {
        val t=Tap('a',80,120,List(3){ centers.getValue('a') })
        for((tap,risk) in listOf(t to .8,t.copy(overlap=true) to 0.0)) {
            val track=SentenceTrack()
            track.push('a',tap,risk,"a")
            assertNull(track.freeze("a"))
            track.reset()
            track.push('a',t,0.0,"a")
            assertNotNull(track.freeze("a"))
            track.reset()
            assertNull(track.freeze("a"))
        }
    }
    @Test fun learningIsBoundedAndRoundTrips() {
        val p=Profile(1,Point(0.0,0.0),centers.keys.associateWith { Point(0.0,0.0) },105,30)
        var l=p.learning
        repeat(20) { l=l.feedback(RepairKind.SPACING,false).feedback(RepairKind.NEIGHBOR,true) }
        assertEquals(listOf(0,-3,0,8),l.context)
        val v5=p.copy(learning=l)
        assertEquals(v5,ProfileCodec.decode(ProfileCodec.encode(v5)))
        val spread=v5.copy(spread=centers.keys.associateWith {Spread(.09,.08)})
        assertEquals(spread,ProfileCodec.decode(ProfileCodec.encode(spread)))
        assertEquals(p,ProfileCodec.decode(ProfileCodec.encode(p)))
        val bytes=ProfileCodec.encode(v5)
        bytes[5]=127
        assertFails { ProfileCodec.decode(bytes) }
        assertEquals(Learning().context,p.learning.context)
        val sample=snapshot("please send me the reeportbefoore lunch")
        assertNotNull(JointSentence(words).repair(sample))
        assertNull(JointSentence(words,l).repair(sample))
    }
}
