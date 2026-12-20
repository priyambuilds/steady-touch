package dev.steadytouch

import kotlin.test.*

class ImeConfirmationsTest {
    private fun pending()=ImeConfirmations().apply { listOf(11,12,13).forEach(::sent) }
    @Test fun coalescedAndExact(){
        val queue=pending()
        assertTrue(queue.intermediate(10,13,12,10,12))
        assertTrue(queue.uncertain)
        assertFalse(queue.intermediate(10,13,13,10,13))
        assertFalse(queue.uncertain)
    }
    @Test fun neverAcceptUnknownRangesOrMovedCarets(){
        assertFalse(pending().intermediate(10,13,12,10,13))
        assertFalse(pending().intermediate(10,13,12,11,12))
        assertFalse(pending().intermediate(10,13,-1,10,12))
        assertFalse(pending().intermediate(10,13,12,-1,-1))
        assertFalse(pending().intermediate(10,14,12,10,12))
        assertFalse(pending().intermediate(10,13,14,10,14))
    }
    @Test fun discardOldAndRepeatedConfirmations(){
        val queue=pending()
        assertTrue(queue.intermediate(10,13,12,10,12))
        assertFalse(queue.intermediate(10,13,11,10,11))
        queue.sent(14)
        queue.sent(15)
        queue.reset()
        assertFalse(queue.intermediate(10,15,14,10,14))
    }
}
