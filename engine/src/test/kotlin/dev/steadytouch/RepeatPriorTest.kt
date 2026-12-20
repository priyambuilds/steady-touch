package dev.steadytouch
import kotlin.test.*
class RepeatPriorTest{
    @Test fun calibratedOnly(){
        val fast=starter.copy(window=65,count=32)
        val slow=fast.copy(window=120)
        assertTrue(fast.repeatPrior(92,true,false)<1)
        assertEquals(1.0,fast.repeatPrior(92,false,true))
        assertEquals(1.0,slow.repeatPrior(82,true,false))
        assertTrue(slow.repeatPrior(82,true,true)>1)
        assertEquals(1.0,starter.repeatPrior(92,true,true))
        assertEquals(1.0,slow.repeatPrior(226,true,true))
    }
}
