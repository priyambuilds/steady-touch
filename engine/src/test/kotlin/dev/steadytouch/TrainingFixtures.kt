package dev.steadytouch

import kotlin.random.Random
import java.io.File
import kotlin.test.Test

/** Offline only. No app contacts, keyboard recordings, or calibration data. */
class TrainingFixtures {
    @Test fun exportSynthetic() {
        if(System.getenv("STEADY_TRAIN")!="1") return
        val words=LiveSessionTest.dictionary
        val r=Random(901)
        val vocab=File("../app/src/main/assets/english.txt").readLines().map { it.substringBefore(' ') }
            .filter { it.length in 3..10 && it.all { c -> c in 'a'..'z' } }.take(9000)
        val pairs=PhraseRescue.pairs
        val lookup=pairs.map { it[0] to it[1] }.toSet()
        val engine=SentenceRepair()
        fun noise(s:String):String {
            val i=r.nextInt(s.length)
            val c=s[i]
            val near=words.neighbors(c).sorted().random(r)
            val edit=when(r.nextInt(7)) {
                0 -> ""
                1 -> "$c$c"
                2 -> "$near"
                3 -> "$c$near"
                4 -> "$c$near$c"
                5 -> "$near$c"
                else -> "$c$c$c"
            }
            return s.replaceRange(i,i+1,edit)
        }
        File("build/synthetic.tsv").printWriter().use { out ->
            repeat(12000) { id ->
                val line=List(3) {
                    if(r.nextBoolean()) pairs.random(r)
                    else List(2){vocab[r.nextInt(if(r.nextBoolean()) 500 else vocab.size)]}
                }.flatten()
                val noisy=line.map { if(it.length<3 || r.nextInt(4)==0) it else noise(it).let { x ->
                    if(x.length>=4 && r.nextBoolean()) noise(x) else x
                } }
                val variants=noisy.map { engine.candidates(it,words) }
                for(i in noisy.indices) {
                    val raw=noisy[i]
                    val opts=variants[i]
                    for((w,cost) in opts) {
                        fun support(j:Int):Double {
                            if(j !in line.indices) return .0
                            fun match(k:String)=(if(j<i) k to w else w to k) in lookup
                            return if(match(noisy[j])) .85 else if(variants[j].keys.take(2).any(::match)) .52 else .0
                        }
                        val features=NeuralRepair.features(raw,w,cost,words.frequencyCost(w) ?: 310,
                            support(i-1),support(i+1),(opts.filterKeys { it!=w }.values.minOrNull() ?: 3.0)-cost)
                        out.println("$id\t"+features.joinToString("\t")+"\t"+if(w==line[i]) "1" else "0")
                    }
                }
            }
        }
    }
}
