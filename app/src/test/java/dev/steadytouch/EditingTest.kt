package dev.steadytouch
import kotlin.test.*
class EditingTest{
    @Test fun earlierWord(){
        assertTrue(Editing.earlier("the worl is here. see it. open the at","the world is here. see it. open the at"))
        assertFalse(Editing.earlier("the worl","the world"))
        assertFalse(Editing.earlier("the worl ","the world "))
    }
    @Test fun shortcut(){
        assertEquals("meet me. ",Editing.period("meet me ",235))
        assertNull(Editing.period("meet me ",90))
        assertNull(Editing.period("meet me ",750))
        assertNull(Editing.period("meet me? ",220))
    }
    @Test fun editorMovement(){
        assertTrue(Editing.owned(10,22,22,12))
        assertFalse(Editing.owned(10,21,22,12))
        assertFalse(Editing.owned(10,22,21,12))
    }
    @Test fun appendInverse(){
        val edit=EarlierEdit()
        edit.capture("a boook on the sh","a book on the sh")
        assertEquals("a boook on the shelf",edit.inverse("a book on the shelf"))
        assertNull(edit.inverse("a book on the shelf now"))
        assertNull(edit.inverse("a book on the shelf"))
        edit.capture("a boook on the sh","a book on the sh")
        assertNull(edit.inverse("a book on my shelf"))
    }
}
