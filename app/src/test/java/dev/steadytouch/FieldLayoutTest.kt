package dev.steadytouch
import android.text.InputType.*
import kotlin.test.*
class FieldLayoutTest{
    @Test fun printable(){
        val keys=(FieldLayout.symbols+FieldLayout.more+rows).joinToString("")+" .,ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        assertTrue((32..126).all{it.toChar() in keys})
    }
    @Test fun routing(){
        fun keys(type:Int)=FieldLayout.forType(type).pad.flatten()
        assertEquals(12,keys(TYPE_CLASS_NUMBER).size)
        assertTrue(keys(TYPE_CLASS_PHONE).containsAll(listOf("+","*","#")))
        assertTrue(keys(TYPE_CLASS_DATETIME).containsAll(listOf("/",":")))
        assertFalse("-" in keys(TYPE_CLASS_NUMBER))
        assertTrue("-" in keys(TYPE_CLASS_NUMBER or TYPE_NUMBER_FLAG_SIGNED))
        assertTrue("." in keys(TYPE_CLASS_NUMBER or TYPE_NUMBER_FLAG_DECIMAL))
        assertEquals("@",FieldLayout.forType(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_EMAIL_ADDRESS).quick)
        assertEquals("/",FieldLayout.forType(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_URI).quick)
        assertTrue("ABC" in FieldLayout.forType(TYPE_CLASS_TEXT,"Verification code").pad.flatten())
        assertTrue(FieldLayout.forType(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_PASSWORD,"pin").pad.isEmpty())
        assertTrue(FieldLayout.forType(TYPE_CLASS_PHONE,pads=false).pad.isEmpty())
    }
}
