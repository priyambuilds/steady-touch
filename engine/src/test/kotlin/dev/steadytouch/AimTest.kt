package dev.steadytouch

import java.io.File
import kotlin.test.*

class AimTest {
    private val words by lazy { File("../app/src/main/assets/english.txt").useLines { Words(it) } }
    private fun lab(options:Options=Options())=EngineLab(starter,options,words,V3Models.bundled)
    private fun type(s:EngineLab,text:String) {
        for(k in text) {
            val time=s.frames.size*350L
            s.add(if(k==' ') Contact(k,null) else Contact(k,Tap(k,time,time+100,List(3){centers.getValue(k)})))
        }
    }
    @Test fun neighboringMissAndRepeat() {
        val s=lab()
        type(s,"nezt ezzam")
        assertEquals("next exam",s.frames.last().aim.output)
        assertEquals("nezt ezzam",s.frames.last().adaptive.output)
        s.undo()
        type(s,"m")
        assertEquals("next exam",s.frames.last().aim.output)
    }
    @Test fun deliberateAndUnknown() {
        for(text in listOf("tezt","z","x","zxzx","vxnp","zoom","taxi","coffee","meet me","mnmn","kal milte hai","hiiii")) {
            val s=lab()
            type(s,text)
            assertEquals(text,s.frames.last().aim.output)
        }
        val s=lab(Options(aim=false))
        type(s,"tezt")
        assertEquals("tezt",s.frames.last().aim.output)
    }
    @Test fun releaseSlip() {
        val x=centers.getValue('x')
        val z=centers.getValue('z')
        val s=lab()
        s.add(Contact('z',Tap('z',0,120,listOf(x,z+Point(.44,0.0),x-Point(.15,0.0)))))
        assertEquals("z",s.frames.single().adaptive.output)
        assertEquals("x",s.frames.single().aim.output)
        s.reset()
        s.add(Contact('z',Tap('z',0,120,listOf(x,z,z))))
        assertEquals("z",s.frames.single().aim.output)
    }
    @Test fun adjacentMissSweep() {
        val dictionary=File("../app/src/main/assets/english.txt").useLines { lines ->
            lines.filter { it.matches(Regex("[a-z]{4,8} [0-9]+")) }.take(2000).map { it.substringBefore(' ') }.toList()
        }
        val rng=kotlin.random.Random(83911)
        val targets=dictionary.shuffled(rng).take(300)
        assertEquals(300,targets.size)
        val report=StringBuilder("condition,samples,v31_edits,v32_edits,improved,worse,exact\n")
        for(kind in listOf("known","neighbor","neighborRepeat","arbitrary")) {
            var before=0; var after=0; var improved=0; var worse=0; var exact=0
            for((i,word) in targets.withIndex()) {
                val target=if(kind=="arbitrary") List(word.length){centers.keys.random(rng)}.joinToString("") else word
                val pos=i%target.length
                val origin=centers.getValue(target[pos])
                val near=centers.filter { (k,v) -> k!=target[pos] && (v-origin).squared<=1.26 }.keys
                val miss=near.elementAt(i%near.size).toString()
                val raw=when(kind) {
                    "neighbor" -> target.replaceRange(pos,pos+1,miss)
                    "neighborRepeat" -> target.replaceRange(pos,pos+1,miss+miss)
                    else -> target
                }
                val session=lab()
                type(session,raw)
                val f=session.frames.last()
                val old=editDistance(target,f.adaptive.output)
                val new=editDistance(target,f.aim.output)
                before+=old; after+=new
                if(new==0) exact++
                if(new<old) improved++
                if(new>old) worse++
            }
            report.appendLine("$kind,${targets.size},$before,$after,$improved,$worse,$exact")
            if(kind=="known") assertEquals(0,after)
        }
        File("build/v32.csv").writeText(report.toString())
    }
}
