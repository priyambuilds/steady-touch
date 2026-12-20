package dev.steadytouch

import kotlin.test.*

class ComfortTest {
    private val bounds=KeyboardFit.Limits.forWindow(800)
    private val old=Comfort(bounds.fit(56,18),21,0)
    @Test fun noMotionBelowThreshold(){
        val track=TrackMotion(0f,0f)
        repeat(120){i->track.move(if(i%2==0)14f else -14f,30f){_,_->fail()}}
    }
    @Test fun horizontalReversalAndVerticalDetents(){
        val track=TrackMotion(50f,50f)
        val moves=mutableListOf<Pair<Int,Int>>()
        fun move(x:Float,y:Float)=track.move(x,y){a,b->moves.add(a to b)}
        move(19f,54f);move(25f,55f);move(41f,59f);move(43f,91f)
        assertEquals(listOf(-1 to 0,-1 to 0,1 to 0,0 to 1),moves)
    }
    @Test fun cleanTrialKeepsLayout(){ assertEquals(old,Comfort.propose(old,bounds,null,0)) }
    @Test fun trialUsesMeasurementsAndRespectsLimits(){
        val profile=Profile(1,Point(.01,.18),emptyMap(),105L,24)
        val proposal=Comfort.propose(old,bounds,profile,4)
        assertEquals(KeyboardFit(68,8),proposal.fit)
        assertEquals(23,proposal.letters)
        assertEquals(1,proposal.gap)
        assertEquals(56,old.fit.pitch)
        assertEquals(75,Comfort.propose(old.copy(fit=bounds.fit(75)),bounds,null).fit.pitch)
    }
    @Test fun strokeControls(){
        assertEquals("1",Strokes.read(listOf(Point(1.0,0.0),Point(1.0,10.0)),true).first())
        assertEquals(listOf("hi"),Strokes.glide("hi".map{centers.getValue(it)},sequenceOf("hi","hi")))
        assertEquals("L",Strokes.read(listOf(Point(0.0,0.0),Point(0.0,9.0),Point(8.0,9.0))).first())
        val words=sequenceOf("now","help","house","hi")
        assertEquals("hi",Strokes.glide("hi".map{centers.getValue(it)},words).first())
        assertTrue(Strokes.read(emptyList()).isEmpty())
    }
}
