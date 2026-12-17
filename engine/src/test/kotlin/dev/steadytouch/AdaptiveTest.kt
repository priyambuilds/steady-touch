package dev.steadytouch

import kotlin.test.*

class AdaptiveTest {
    private val profile = Profile(1,Point(-.26,0.0),centers.keys.associateWith { Point(-.26,0.0) },120,60)
    private fun tap(key:Char='n', dx:Double=.46, time:Long=0) =
        Tap(key,time,time+35,List(3) { centers.getValue(key)+Point(dx,0.0) })
    private val aim = Feedback.Aim('n','m',tap().at(1))

    @Test fun undoProtectsRawKeyOnly() {
        val updated = profile.learn(aim,false)
        assertEquals(Decision.Replace('m'),Decoder(profile).decide(tap()))
        assertEquals(Decision.Keep('n'),Decoder(updated).decide(tap()))
        assertEquals(Decision.Replace('w'),Decoder(updated).decide(tap('q')))
        assertEquals(1,updated.learning.updates)
    }
    @Test fun confirmCalibratesTarget() {
        val updated=profile.learn(aim,true)
        assertTrue(updated.offset('m').x < profile.offset('m').x)
        assertEquals(profile.offset('n'),updated.offset('n'))
    }
    @Test fun boundedLearning() {
        var model=profile
        repeat(150) { model=model.learn(aim,false) }
        assertTrue(model.learning['n'].shift.squared <= .014401)
        assertEquals(.65,model.learning['n'].caution)
        assertEquals(profile,model.copy(learning=Learning()))
    }
    @Test fun restorePreservesDeliberateInterval() {
        fun second(model:Profile, key:Char):Decision {
            val d=Decoder(model,Options(strength=100))
            d.decide(tap(key,0.0))
            return d.decide(tap(key,0.0,80))
        }
        val updated=profile.learn(Feedback.Repeat('e',45),false)
        assertIs<Decision.Keep>(second(updated,'e'))
        assertEquals(Decision.Suppress,second(updated,'a'))
    }
    @Test fun silenceDoesNotTrain() {
        val d=Decoder(profile)
        d.decide(tap())
        assertEquals(aim,d.feedback)
        d.decide(tap('q',0.0,200))
        assertNull(d.feedback)
        assertEquals(Learning(),profile.learning)
    }
    @Test fun motionCanOnlyReduceIntervention() {
        val d=Decoder(profile)
        assertEquals(Decision.Keep('n'),d.decide(tap(),.65))
        assertNull(d.feedback)
        d.decide(tap('a',0.0))
        assertIs<Decision.Keep>(d.decide(tap('a',0.0,110),.5))
        assertIs<Decision.Keep>(Decoder(profile).decide(tap(),1.0))
    }
    @Test fun noConflictingSuppression() {
        val d=Decoder(profile)
        d.decide(tap(dx=.26))
        assertIs<Decision.Keep>(d.decide(tap(time=60)))
    }
    @Test fun deliberateSlide() {
        val t=tap()
        val slide=t.copy(points=listOf(centers.getValue('b'),t.at(1),t.at(2)))
        assertIs<Decision.Keep>(Decoder(profile).decide(slide))
    }
    @Test fun unequalSpread() {
        val data=centers.map { (key,p) ->
            Label(key,Tap(key,0,40,List(3) { p+Point(if(key.code%2==0) .25 else -.25,0.0) }))
        }
        assertTrue(Trainer.fit(data,emptyList())!!.axisWeight < 1)
    }
    @Test fun motionQuality() {
        val samples=MotionWindow()
        val dt=20_000_000L
        repeat(5) { samples.add(it*dt,0.0,9.8,0.0) }
        assertNull(samples.risk(5*dt,false))
        repeat(10) { samples.add((it+5)*dt,0.0,9.8,0.0) }
        assertEquals(0.0,samples.risk(15*dt,false))
        assertNull(samples.risk(30*dt,false))
        samples.add(31*dt,0.0,9.8,0.0)
        assertNull(samples.risk(31*dt,false))
        repeat(20) { samples.add((it+32)*dt,if(it%2==0) 5.0 else -5.0,9.8,0.0) }
        assertEquals(1.0,samples.risk(52*dt,false))
        samples.clear()
        assertNull(samples.risk(52*dt,false))
    }
    @Test fun steadyRotation() {
        val samples=MotionWindow()
        repeat(20) { samples.add(20_000_000L*it,1.5,0.0,0.0) }
        assertEquals(1.0,samples.risk(400_000_000L,true))
    }
    @Test fun versionOneMigration() {
        val v1=ProfileCodec.encode(profile).copyOf(36 + 26*16)
        v1[3]=1
        assertEquals(profile,ProfileCodec.decode(v1))
    }
    @Test fun learnedModelRoundTrip() {
        val learned=profile.learn(aim,false).learn(Feedback.Repeat('e',55),false)
        assertEquals(learned,ProfileCodec.decode(ProfileCodec.encode(learned)))
    }
    @Test fun malformedProfile() {
        assertFails { ProfileCodec.decode(ProfileCodec.encode(profile.copy(axisWeight=Double.NaN))) }
        assertFails { ProfileCodec.decode(byteArrayOf(0,0,0,2)) }
    }
}
