package dev.steadytouch
import kotlin.test.*
class GestureFitTest {
    @Test fun independentAxes(){
        val p=Profile(1,Point(.0,.0),emptyMap(),80,50,spread=centers.mapValues{Spread(.18,.04)})
        assertEquals(GestureFit(),GestureFit.from(null))
        val fit=GestureFit.from(p)
        assertEquals(GestureFit(22,31,140),fit)
        TrackMotion(0f,0f,fit).move(20f,0f){_,_->fail()}
    }
}
