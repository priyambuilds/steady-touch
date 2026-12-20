package dev.steadytouch

import kotlin.test.*

class TouchMapTest {
    private fun contacts(text:String,offset:(Char)->Double) = text.mapIndexed { i,k ->
        if(k==' ') Contact(' ',null) else {
            val point=centers.getValue(k)+Point(offset(k),0.0)
            val key=centers.minBy { (point-it.value).squared }.key
            Contact(key,Tap(key,350L*i,350L*i+90,List(3){point}))
        }
    }
    private fun train(offset:(Char)->Double):Trial {
        val trial=Trial(starter,Options(),null,true)
        trial.prompts.take(4).forEach { trial.submit(contacts(it,offset)) }
        return trial
    }
    @Test fun learnsRegionalAimAndGeneralizes() {
        val trial=train { if(centers.getValue(it).x<4.0) -.34 else .05 }
        val p=assertNotNull(trial.candidate)
        assertTrue(p.offset('x').x < p.offset('p').x-.12)
        val check=contacts("xvzx") { if(it=='x') -.54 else 0.0 }
        assertEquals("zvzz",replayContacts(check,starter,Options(),null).output)
        assertEquals("xvzx",trial.live(check).output)
        assertEquals("zvzz",replayContacts(check,p,Options(aim=false),null).output)
        assertEquals("zvzz",replayContacts(check.map { it.copy(motion=1.0) },p,Options(),null).output)
        assertEquals(p,ProfileCodec.decode(ProfileCodec.encode(p)))
        assertFails { ProfileCodec.decode(ProfileCodec.encode(p).dropLast(1).toByteArray()) }
    }
    @Test fun validationIndependentAndSaveGated() {
        val trial=train { -.28 }
        val frozen=trial.candidate
        trial.prompts.drop(4).forEach { trial.submit(contacts(it) { k -> if(k=='x') -.56 else 0.0 }) }
        assertSame(frozen,trial.candidate)
        assertTrue(trial.canSave)
        assertEquals(0,trial.validation.sumOf { it.candidate })
        assertFalse(trial.report().contains("zvxp"))
        val clean=train { 0.0 }
        clean.prompts.drop(4).forEach { clean.submit(contacts(it){0.0}) }
        assertFalse(clean.canSave)
    }
    @Test fun fastCenteredDoublesAndCrossing() {
        val trial=train { -.28 }
        fun rapid(text:String):String {
            val taps=contacts(text) { if(it=='x') -.55 else 0.0 }.mapIndexed { i,c ->
                c.copy(tap=c.tap!!.copy(down=i*70L,up=i*70L+2))
            }
            return trial.live(taps).output
        }
        assertEquals("xvzx",rapid("xvzx"))
        assertEquals("coffee",rapid("coffee"))
        assertTrue(rapid("zzzzz").length in 1..2)
    }
    @Test fun refuseSparseAndKeepDeliberateRepeats() {
        assertNull(starter.withTouchMap(emptyList()))
        val trial=train { -.24 }
        for(text in listOf("xxzz","mnmn","coffee","vzxq","zzzz")) {
            assertEquals(text,trial.live(contacts(text){0.0}).output)
        }
    }
}
