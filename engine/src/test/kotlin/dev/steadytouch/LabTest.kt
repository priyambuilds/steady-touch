package dev.steadytouch

import java.io.File
import kotlin.test.*

class LabTest {
    private val words by lazy { File("../app/src/main/assets/english.txt").useLines { Words(it) } }
    private val models=assertNotNull(V3Models.bundled)
    private fun lab()=EngineLab(starter,Options(),words,models)
    private fun contact(k:Char,dx:Double,i:Int)=Contact(k,Tap(k,i*45L,i*45L+2,List(3){centers.getValue(k)+Point(dx,0.0)}))
    @Test fun rapidDistinctCenters() {
        for(sequence in listOf("mnmn","vbnb","erere","sasas","poiuy")) {
            val session=lab()
            sequence.forEachIndexed { i,k ->
                session.add(contact(k,if(i%2==0) -.04 else .04,i))
                assertEquals(sequence.take(i+1),session.frames.last().next.output)
                assertEquals(sequence.take(i+1),session.frames.last().adaptive.output)
            }
        }
    }
    @Test fun comparisonCannotResurrectClearedSamples() {
        val s=lab()
        s.add(contact('m',0.0,0))
        val job=assertNotNull(s.comparison())
        s.reset()
        s.accept(job())
        assertTrue(s.scores.isEmpty())
        assertTrue(s.frames.isEmpty())
    }
    @Test fun burstMustEndAtDistantLetter() {
        for(seed in 1..250) {
            val rng=kotlin.random.Random(seed)
            var time=0L
            val session=lab()
            "mnmeet me".forEachIndexed { i,k ->
                val dx=when(i){0->-.389; 1->.398; 2->-.426; else->0.0}
                time+=rng.nextLong(60,205)
                session.add(if(k==' ') Contact(k,null) else
                    Contact(k,Tap(k,time,time+rng.nextLong(1,8),List(3){centers.getValue(k)+Point(dx,0.0)})))
            }
            val f=session.frames.last()
            if(f.next.output=="meet me") assertEquals("meet me",f.adaptive.output,"seed $seed")
        }
    }
    @Test fun returningThenDouble() {
        val session=lab()
        "mnmeet".forEachIndexed { i,k -> session.add(contact(k,when(k){'m'->-.36;'n'->.38;else->0.0},i)) }
        assertEquals("meet",session.frames.last().next.output)
        assertEquals("meet",session.frames.last().adaptive.output)
        session.undo()
        assertEquals("mee",session.frames.last().next.output)
        assertFalse(session.report().contains("mee"))
        session.reset()
        assertTrue(session.frames.isEmpty())
    }
    @Test fun sameSequenceDifferentPrompt() {
        val s=lab()
        fun sample():LabFrame {
            "hello".forEachIndexed { i,k -> s.add(contact(k,0.0,i)) }
            return s.frames.last().next
        }
        val first=sample()
        s.submit()
        assertEquals(first,sample())
    }
    @Test fun errorTypesAndRecovery() {
        assertEquals(LabErrors(extra=1),labErrors("met","meet"))
        assertEquals(LabErrors(missing=1),labErrors("meet","met"))
        assertEquals(LabErrors(wrong=2),labErrors("ab","ba"))
        val session=lab()
        session.add(contact('a',0.0,0))
        session.add(contact('b',0.0,1))
        session.undo()
        session.submit()
        assertEquals(1,session.scores.single().undoCount)
        assertEquals(7,session.scores.single().v3)
    }
    @Test fun pairedSyntheticBenchmark() {
        val metrics=sortedMapOf<String,IntArray>()
        javaClass.getResourceAsStream("/v3-synthetic.tsv")!!.bufferedReader().useLines { lines ->
            lines.forEach { line ->
                val fields=line.split('\t')
                val (kind,target,raw)=fields
                val s=lab()
                val physical=SequenceV3(starter,Options(),models)
                var unprotected=""
                var time=0L
                for((i,k) in raw.withIndex()) {
                    val (x,y,g,d)=fields[i+3].split(',').map(String::toDouble)
                    val point=centers.getValue(k)+Point(x,y)
                    time+=g.toLong()
                    val c=Contact(k,Tap(k,time,time+d.toLong(),List(3){point}))
                    s.add(c)
                    unprotected=physical.push(c).output
                    time+=d.toLong()
                }
                val last=s.frames.last()
                val breakdown=listOf(last.baseline,last.next.output).map {
                    labErrors(target,it).also { e -> assertEquals(editDistance(target,it),e.total) }
                }
                for(group in listOf("overall",kind)) {
                    val bucket=metrics.getOrPut(group) { IntArray(12) }
                    bucket[0]++
                    bucket[1]+=target.length
                    bucket[2]+=editDistance(target,raw)
                    bucket[3]+=editDistance(target,last.baseline)
                    bucket[4]+=editDistance(target,last.next.output)
                    bucket[5]+=editDistance(target,unprotected)
                    breakdown.forEachIndexed { index,e ->
                        bucket[6+index*3]+=e.extra
                        bucket[7+index*3]+=e.missing
                        bucket[8+index*3]+=e.wrong
                    }
                }
            }
        }
        assertEquals(384,metrics.getValue("overall")[0])
        File("build/v3-comparison.csv").writeText("condition,samples,characters,raw_edits,v2_edits,v3_edits,v3_no_lexicon,v2_extra,v2_missing,v2_wrong,v3_extra,v3_missing,v3_wrong\n"+
            metrics.entries.joinToString("\n") { it.key+","+it.value.joinToString(",") }+"\n")
    }
}
