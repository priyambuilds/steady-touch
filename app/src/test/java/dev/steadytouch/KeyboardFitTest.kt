package dev.steadytouch

import dev.steadytouch.KeyboardFit.Handle.*
import kotlin.test.*

class KeyboardFitTest {
    private val limits=KeyboardFit.Limits.forWindow(830)
    private val original=limits.fit()
    @Test fun topKeepsLowerEdgeAndUsesTotalTravel(){
        val raised=original.drag(MOVE,-60f,limits)
        assertEquals(KeyboardFit(66,60),raised.drag(TOP,-40f,limits))
        assertEquals(KeyboardFit(49,60),raised.drag(TOP,920f,limits))
        assertEquals(original,original.drag(TOP,1f,limits))
    }
    @Test fun lowerEdgeKeepsTopStillAndStopsAtNavigation(){
        val smaller=original.drag(BOTTOM,-20f,limits)
        assertEquals(KeyboardFit(51,20),smaller)
        assertEquals(original,smaller.drag(BOTTOM,120f,limits))
        assertEquals(original,original.drag(BOTTOM,200f,limits))
    }
    @Test fun moveDoesNotStretch(){
        assertEquals(original,original.drag(MOVE,300f,limits))
        assertEquals(KeyboardFit(56,176),original.drag(MOVE,-900f,limits))
    }
    @Test fun stayInBoundsForRepeatedDragsAndBadSettings(){
        for(height in listOf(320,450,480,520,620,840)){
            val bounds=KeyboardFit.Limits.forWindow(height)
            var fit=bounds.fit(Int.MAX_VALUE,Int.MAX_VALUE)
            for(i in 1..1000){
                val handle=KeyboardFit.Handle.values()[i%3]
                val next=fit.drag(handle,(i*37%461-230).toFloat(),bounds)
                assertTrue(next.pitch in bounds.min..bounds.max)
                assertTrue(next.lift>=0 && next.lift+4*next.pitch<=bounds.available)
                if(handle==BOTTOM)assertEquals(fit.pitch*4+fit.lift,next.pitch*4+next.lift)
                if(handle==TOP)assertEquals(fit.lift,next.lift)
                fit=next
            }
        }
    }
}
