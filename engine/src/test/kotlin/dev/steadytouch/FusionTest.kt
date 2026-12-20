package dev.steadytouch

import kotlin.test.*

class FusionTest {
    @Test fun contactTimeAndClockGaps() {
        val window=MotionWindow()
        repeat(20){window.add(it*20_000_000L,0.0,0.0,9.8)}
        assertEquals(0.0,window.during(300000000,380000000,false))
        assertNull(window.during(480000000,580000000,false))
        window.add(400000000,2.5,0.0,9.8)
        assertTrue(window.during(360000000,400000000,false)!!>0)
        window.clear()
        assertNull(window.during(0,400000000,false))
    }
    @Test fun pairedMotion() {
        val p=centers.getValue('w')
        val t=Tap('w',0,80,listOf(p,p+Point(.43,.0),p))
        assertNull(MotionFusion.estimate(null,null,1.0,t))
        assertEquals(.9,MotionFusion.estimate(.9,.4,.9,t))
        assertEquals(.2,MotionFusion.estimate(.2,.1,null,t))
        assertEquals(0.0,MotionFusion.estimate(0.0,0.0,.9,t))
        val held=MotionFusion.estimate(.3,.25,.8,t)!!
        assertTrue(held>MotionFusion.estimate(.3,.25,.8,t.copy(posture=1))!!)
        assertTrue(held>MotionFusion.estimate(.3,.25,.8,t.copy(points=List(3){p}))!!)
    }
}
