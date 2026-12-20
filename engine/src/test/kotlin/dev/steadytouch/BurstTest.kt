package dev.steadytouch

import java.io.File
import kotlin.math.*
import kotlin.random.Random
import kotlin.test.*

class BurstTest {
    private val words by lazy { File("../app/src/main/assets/english.txt").useLines { Words(it) } }
    private val models=assertNotNull(V3Models.bundled)

    @Test fun evidenceNeedsHistoryAndExpires() {
        val burst=BurstEvidence()
        assertEquals(0.0,burst.observe(.95,40))
        assertTrue(burst.observe(.95,40)>0)
        assertEquals(0.0,burst.observe(.4,40))
        assertEquals(0.0,burst.observe(.95,800))
        assertEquals(0.0,burst.observe(.95,40))
        burst.reset()
        assertEquals(0.0,burst.observe(.95,40))
    }

    // Separate virtual people and arbitrary targets. Every condition uses identical intended text.
    private fun simulated(seed:Int,kind:String):Pair<String,List<Contact>> {
        val r=Random(seed)
        val target=List(8) { centers.keys.elementAt(r.nextInt(26)) }.joinToString("")
        val bias=r.nextDouble(-.17,.17)
        val pace=r.nextInt(90,310)
        val taps=mutableListOf<Contact>()
        var time=0L
        fun add(point:Point,gap:Int,duration:Int) {
            val k=centers.minBy { (it.value-point).squared }.key
            time+=gap
            taps+=Contact(k,Tap(k,time,time+duration,List(3){point}))
            time+=duration
        }
        for(k in target) {
            val origin=centers.getValue(k)+Point(bias+r.nextDouble(-.2,.2),r.nextDouble(-.25,.25))
            add(origin,r.nextInt(pace/2,pace*2),r.nextInt(55,150))
            if(kind=="control" || r.nextDouble()>.68) continue
            repeat(r.nextInt(1,5)) {
                val width=if(kind=="lateral") .95 else .3
                add(origin+Point(r.nextDouble(-width,width),r.nextDouble(-.32,.32)),
                    if(kind=="delayed") r.nextInt(95,220) else r.nextInt(15,100),r.nextInt(20,100))
            }
        }
        return target to taps
    }

    @Test fun comparePolicies() {
        val csv=StringBuilder("condition,samples,characters,raw,v2,original,adaptive,burstOnly,agreementOnly,noDouble,noCenter,noFallback,tree,gru,oldExtra,oldMissing,oldWrong,newExtra,newMissing,newWrong,unified,extra,missing,wrong\n")
        for(kind in listOf("control","dense","lateral","delayed","previous")) {
            val totals=IntArray(23)
            fun compare(target:String,taps:List<Contact>) {
                val v2=ContactStream(starter,Options(),words)
                taps.forEach { v2.push(it) }
                totals[0]++
                totals[1]+=target.length
                totals[2]+=editDistance(target,taps.joinToString("") { it.key.toString() })
                totals[3]+=editDistance(target,v2.result().output)
                val shared=labErrors(target,replayContacts(taps,starter,Options(),words,unified=true).output)
                totals[19]+=shared.total
                totals[20]+=shared.extra
                totals[21]+=shared.missing
                totals[22]+=shared.wrong
                for(policy in LabPolicy.entries.filter { it!=LabPolicy.AIM && it!=LabPolicy.UNIFIED }) {
                    val d=SequenceV3(starter,Options(),models,words,policy)
                    val errors=labErrors(target,taps.map(d::push).last().output)
                    totals[4+policy.ordinal]+=errors.total
                    if(policy==LabPolicy.ORIGINAL || policy==LabPolicy.ADAPTIVE) {
                        val i=if(policy==LabPolicy.ORIGINAL) 13 else 16
                        totals[i]+=errors.extra
                        totals[i+1]+=errors.missing
                        totals[i+2]+=errors.wrong
                    }
                }
            }
            if(kind=="previous") {
                javaClass.getResourceAsStream("/v3-synthetic.tsv")!!.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        val fields=line.split('\t')
                        var time=0L
                        compare(fields[1],fields[2].mapIndexed { i,k ->
                            val (x,y,g,d)=fields[i+3].split(',').map(String::toDouble)
                            time+=g.toLong()
                            val t=Tap(k,time,time+d.toLong(),List(3){ centers.getValue(k)+Point(x,y) })
                            time=t.up
                            Contact(k,t)
                        })
                    }
                }
                assertEquals(346,totals[4])
            } else for(i in 0 until 96) {
                val (target,taps)=simulated(78421+i,kind)
                compare(target,taps)
            }
            if(kind=="control") assertEquals(0,totals[19],"Clean input must remain intact")
            csv.appendLine(kind+","+totals.joinToString(","))
        }
        File("build/v31.csv").writeText(csv.toString())
    }
}
