package dev.steadytouch

import kotlin.test.*

class IntentTest {
    private fun touch(c:Char,at:Long,x:Double=0.0,hold:Long=80)=
        Tap(c,at,at+hold,List(3){centers.getValue(c)+Point(x,0.0)})
    private fun line(s:String,x:Double=0.0)=s.mapIndexed { i,c ->
        Contact(c,if(c==' ') null else touch(c,300L*i,x))
    }
    @Test fun returnTripRevisesOwnedText() {
        val e=IntentEngine(starter)
        e.decide(touch('m',0,-.15))
        assertIs<Decision.Keep>(e.decide(touch('n',160,.22),owned="m"))
        assertEquals(Decision.Suppress,e.decide(touch('m',320,-.15),owned="mn"))
        assertEquals(Revision("mn","m"),e.revision)
    }
    @Test fun separatedCentersAndDoublesSurvive() {
        for(s in listOf("mnmn","coffee","vxnp","book time","call me soon")) {
            assertEquals(s,replayContacts(line(s),starter,Options(),null).output)
        }
    }
    @Test fun noUnownedRewriteOrMotionChange() {
        for(owned in listOf(null,"x")) {
            val e=IntentEngine(starter)
            e.decide(touch('m',0,-.15))
            e.decide(touch('n',160,.22),owned="m")
            e.decide(touch('m',320,-.15),owned=owned)
            assertNull(e.revision)
            assertIs<Decision.Keep>(e.decide(touch('m',480,-.15),.9))
        }
    }
    @Test fun longerSameKeyGap() {
        val seq=List(2){Contact('m',touch('m',it*250L))}
        assertEquals("mm",replayContacts(seq,starter,Options(),null,true).output)
        assertEquals("m",replayContacts(seq,starter,Options(),null).output)
        assertEquals("mm",replayContacts(seq,starter,Options(repeats=false),null).output)
    }
    @Test fun shortTapsKeepDoublesAndRejectThird() {
        val lexicon=Words(sequenceOf("coffee 410","meet 350"))
        val sequence="cofffeee".mapIndexed { i,c -> Contact(c,touch(c,i*65L,hold=1)) }
        assertEquals("coffee",replayContacts(sequence,starter,Options(),lexicon).output)
        assertEquals("cofe",replayContacts(sequence,starter,Options(),lexicon,true).output)
    }
    @Test fun movementFeatures() {
        val path=PathFeatures(Point(0.0,0.0),0)
        path.add(Point(.25,0.0),10,.3,.1)
        path.add(Point(0.0,0.0),20,.4,.2)
        assertEquals(1,path.result().reversals)
        assertEquals(.5,path.result().length)
        assertTrue(path.result().peakSpeed>0)
    }
    @Test fun alignedTrainingAndCodec() {
        val f=CalibrationFit()
        repeat(3) { f.add("hello",line("hello").toMutableList().apply { add(1,Contact('h',touch('h',150))) }) }
        val fit=assertNotNull(f.fit())
        assertTrue(f.extras>=2)
        assertNotEquals(Motor.prior,fit.motor.weights)
        val bytes=ProfileCodec.encode(fit)
        assertEquals(fit,ProfileCodec.decode(bytes))
        val v2=bytes.copyOf(bytes.size-8*(1+Motor.prior.size))
        v2[3]=2
        assertEquals(Motor(),ProfileCodec.decode(v2).motor)
    }
    @Test fun unseenChecksDoNotTrain() {
        val session=Trial(starter,Options(),null)
        session.prompts.take(4).forEach { session.submit(line(it)) }
        val p=assertNotNull(session.candidate)
        assertEquals("zz",session.live(line("zz")).output)
        session.prompts.drop(4).forEach { session.submit(line(it)) }
        assertSame(p,session.candidate)
        assertFalse(session.canSave)
        assertFalse(session.report().contains("coffee"))
        assertTrue(session.done)
    }
    @Test fun betterFitOnlyWhenItHelpsOnChecks() {
        val session=Trial(starter,Options(),null)
        session.prompts.take(4).forEach { session.submit(line(it,-.3)) }
        val proposed=assertNotNull(session.candidate)
        assertTrue(proposed.bias.x<-.2)
        val sample=line("book time").toMutableList()
        sample[0]=Contact('v',touch('v',0,.48))
        session.submit(sample)
        assertFalse(session.canSave)
        session.prompts.takeLast(2).forEach { session.submit(line(it)) }
        assertTrue(session.canSave)
    }
    @Test fun rejectUnusableTraining() {
        val session=Trial(starter,Options(),null)
        session.prompts.forEach { session.submit(line("x")) }
        assertNull(session.candidate)
        assertFalse(session.canSave)
    }
}
