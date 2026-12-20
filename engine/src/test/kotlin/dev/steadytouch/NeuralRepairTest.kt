package dev.steadytouch
import kotlin.test.*

class NeuralRepairTest {
    private val words get()=LiveSessionTest.dictionary
    @Test fun pytorchParity() {
        assertEquals("hte quick brown",SequenceRepair.decode("hte quuiickk bbroown"))
        assertEquals("garden",SequenceRepair.decode("ggardden"))
        assertTrue(NeuralRepair.available)
        assertEquals(.19741939008235931,NeuralRepair.score(DoubleArray(14)),.000001)
    }
    @Test fun savedSpellingsStayLiteral() {
        val session=LiveSession(null){listOf("nezt")}
        assertEquals("nezt",session.update("nezt",emptyList(),words,true))
        assertEquals("nezt",session.boundary("nezt",words,true))
    }
    @Test fun contextualWordRequiresExplicitPhraseAndNoise() {
        val ctx=SentenceRepair { listOf("my red book") }
        ctx.repair("my","mmy",words,0)
        ctx.repair("my fed","fed",words,0)
        assertEquals("my red book",ctx.repair("my fed book","boook",words,0))
        ctx.clear()
        assertEquals("my fed book",ctx.repair("my fed book","book",words,0))
    }
}
