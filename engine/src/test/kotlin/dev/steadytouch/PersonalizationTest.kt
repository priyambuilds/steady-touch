package dev.steadytouch
import kotlin.test.*

class PersonalizationTest {
    private fun tap(k:Char,x:Double,time:Long)=Tap(k,time,time+40,List(3){centers.getValue(k)+Point(x,0.0)})
    @Test fun edgeNeedsThreeManualReplacements() {
        val h=CorrectionHistory()
        repeat(3) {
            h.literal(tap('f',.45,1),1)
            h.erased()
            assertEquals(it==2,h.literal(tap('g',0.0,300),1)!=null)
        }
        h.clear()
        repeat(4) {
            h.literal(tap('f',0.0,1),1); h.erased()
            assertNull(h.literal(tap('g',0.0,300),1))
        }
    }
    @Test fun shortCalibrationStillRequiresChecks() {
        val s=Trial(starter,Options(),null,true,true)
        repeat(3) {
            s.submit(s.prompts[it].mapIndexed { i,c -> Contact(c,if(c==' ') null else tap(c,.12,i*300L)) })
        }
        assertEquals(3,s.trainCount)
        assertEquals(6,s.prompts.size)
        assertFalse(s.canSave)
    }
    @Test fun driftExpires() {
        val state=AdaptiveContext()
        repeat(14) {state.observe(tap('f',.22,it*300L),starter,0.0)}
        assertTrue(state.localShift('f').x>0)
        state.observe(tap('g',0.0,23000),starter,0.0)
        assertEquals(0.0,state.localShift('f').x)
    }
}
