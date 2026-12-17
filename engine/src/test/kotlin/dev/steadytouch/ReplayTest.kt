package dev.steadytouch

import kotlin.test.*

class ReplayTest {
    private fun sample(key:Char, pos:Point, time:Long, duration:Long=35) =
        Tap(key,time,time+duration,List(3){pos})
    private val profile = Trainer.fit(centers.map { (key,pos) ->
        Label(key,sample(key,pos-Point(.26,0.0),0))
    },listOf(350,360,370))!!

    @Test fun replaySyntheticPractice() {
        val reference="meet apple coffee"
        val trace=reference.mapIndexed { index,key ->
            when(index) {
                0 -> sample('n',Point(7.46,2.5),0)
                else -> sample(key,centers[key] ?: Point(0.0,0.0),index*240L)
            }
        }
        val decoder=Decoder(profile)
        val output=buildString {
            trace.forEach {
                when(val d=decoder.decide(it)) {
                    is Decision.Keep -> append(d.key)
                    is Decision.Replace -> append(d.key)
                    Decision.Suppress -> Unit
                }
            }
        }
        assertEquals(1,editDistance(reference,trace.map { it.key }.joinToString("")))
        assertEquals(reference,output)
    }
    @Test fun noLearningFromOutliers() {
        assertNull(Trainer.fit(centers.map { (k,_) -> Label(k,sample(k,Point(12.0,12.0),0)) }, emptyList()))
    }
    @Test fun settingsDisableAssistance() {
        for (opts in listOf(Options(false,false), Options(strength=0))) {
            val decoder=Decoder(profile,opts)
            assertIs<Decision.Keep>(decoder.decide(sample('n',Point(7.46,2.5),0)))
            assertIs<Decision.Keep>(decoder.decide(sample('n',Point(7.46,2.5),50)))
        }
    }
    @Test fun sessionReset() {
        val d=Decoder(profile)
        d.decide(sample('a',centers.getValue('a'),0))
        d.clear()
        assertIs<Decision.Keep>(d.decide(sample('a',centers.getValue('a'),50)))
    }
    @Test fun timingWithoutProximity() {
        val d=Decoder(profile,Options(aim=false))
        val e=centers.getValue('e')
        d.decide(sample('e',e,0))
        assertIs<Decision.Keep>(d.decide(sample('e',e+Point(.36,0.0),50)))
    }
    @Test fun protectNumbers() {
        val d=Decoder(profile)
        repeat(4) { assertIs<Decision.Keep>(d.decide(sample('1',Point(.5,.5),it*50L))) }
    }
}
