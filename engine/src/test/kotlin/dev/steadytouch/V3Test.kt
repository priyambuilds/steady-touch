package dev.steadytouch

import kotlin.test.*

class V3Test {
    private val m=assertNotNull(V3Models.bundled)
    private fun letter(k:Char,i:Int,dx:Double=0.0)=Contact(k,Tap(k,300L*i,300L*i+95,List(3){centers.getValue(k)+Point(dx,0.0)}))
    @Test fun pythonParity() {
        for(name in listOf("tree-golden","golden")) {
            val h=DoubleArray(12)
            javaClass.getResourceAsStream("/v3-$name.txt")!!.bufferedReader().useLines { lines ->
                lines.forEach {
                    val row=it.split(" ").map(String::toDouble)
                    val x=row.take(10).toDoubleArray()
                    assertEquals(row.last(),if(name=="golden") m.recurrent(x,h) else m.tree(x),1e-5)
                }
            }
        }
    }
    @Test fun cleanCentersAndDoubles() {
        for(s in listOf("coffee","vxnp","mnmn","meet","book","hello")) {
            val d=SequenceV3(starter,Options(),m)
            assertEquals(s,s.mapIndexed { i,k -> d.push(letter(k,i)) }.last().output)
        }
    }
    @Test fun fallbackAndBoundaries() {
        for(d in listOf(SequenceV3(starter,Options(),null),SequenceV3(starter,Options(strength=0),m))) {
            repeat(4) { assertEquals("m".repeat(it+1),d.push(letter('m',it)).output) }
        }
        val d=SequenceV3(starter,Options(),m)
        d.push(letter('a',0))
        assertEquals("aa",d.push(letter('a',0)).output)
        assertEquals("aa ",d.push(Contact(' ',null)).output)
        assertEquals("aa x",d.push(Contact('x',Tap('x',0,1,emptyList()))).output)
    }
    @Test fun stablePrefixAndDeterministic() {
        val a=SequenceV3(starter,Options(),m)
        val b=SequenceV3(starter,Options(),m)
        var before=""
        repeat(96) { i ->
            val k="mnmnnmewr"[i%9]
            val sample=letter(k,i,if(k=='m') -.42 else .38)
            val result=a.push(sample)
            assertEquals(result,b.push(sample))
            assertTrue(result.output.startsWith(before.dropLast(4)))
            before=result.output
        }
    }
    @Test fun syntheticBurst() {
        val d=SequenceV3(starter,Options(),m)
        d.push(letter('m',0))
        val f=d.push(Contact('m',Tap('m',115,143,List(3){centers.getValue('m')})))
        assertEquals("m",f.output)
        assertEquals("mm",f.runner)
    }
}
