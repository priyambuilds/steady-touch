package dev.steadytouch

import kotlin.math.*

/** Non-generative sentence repair. Score a candidate against the actual
 * contacts and context on both sides. No model access to a host editor. */
object NeuralRepair {
    private val weights by lazy {
        runCatching {
            val lines=checkNotNull(javaClass.getResourceAsStream("/v9-repair.txt")).bufferedReader().use { it.readLines() }
            require(lines.first()=="ST9 14 24 8")
            lines.drop(1).mapIndexed { i,row ->
                val v=row.split(" ").map(String::toDouble).toDoubleArray()
                require(v.size==listOf(336,24,192,8,8,1)[i] && v.all { it.isFinite() })
                v
            }.also { require(it.size==6) }
        }.getOrNull()
    }
    fun packed()=weights.orEmpty().flatMap { layer -> layer.map { it.toFloat() } }.toFloatArray()
    val available get()=weights!=null
    fun features(raw:String,w:String,cost:Double,frequency:Int,left:Double,right:Double,margin:Double):DoubleArray {
        val collapsed=buildString { for(k in raw) if(lastOrNull()!=k) append(k) }
        val d=editDistance(raw,w)
        return doubleArrayOf(cost-frequency*.0035,frequency/500.0,left,right,
            (raw.length-w.length).coerceIn(-3,5)/4.0,w.length/10.0,
            d.toDouble()/raw.length,editDistance(collapsed,w).toDouble()/w.length,
            raw.commonPrefixWith(w).length.toDouble()/w.length,raw.commonSuffixWith(w).length.toDouble()/w.length,
            (raw.length-collapsed.length).toDouble()/raw.length,
            if(w.first()==raw.first()) 1.0 else 0.0, if(w.last()==raw.last()) 1.0 else 0.0,
            margin.coerceIn(-1.0,1.0))
    }
    fun score(input:DoubleArray):Double {
        val weights=weights ?: return .5
        var x=input
        for(layer in 0..2) {
            val m=weights[2*layer]
            x=DoubleArray(weights[2*layer+1].size) { i ->
                var sum=weights[2*layer+1][i]
                for(j in x.indices) sum+=m[i*x.size+j]*x[j]
                if(layer==2) sum else max(0.0,sum)
            }
        }
        return 1.0/(1+exp(-x[0]))
    }
}
