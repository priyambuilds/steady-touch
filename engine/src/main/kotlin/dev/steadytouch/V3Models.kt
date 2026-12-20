package dev.steadytouch

import java.security.MessageDigest
import kotlin.math.*

private fun sigmoid(z:Double)=1.0/(1+exp(-z))

/** Immutable synthetic research weights. Recurrent memory is per typing stream. */
class V3Models private constructor(private val trees:List<List<DoubleArray>>,private val bias:Double,
                                   private val gru:List<DoubleArray>) {
    companion object {
        private fun resource(name:String,hash:String):List<String> {
            val data=checkNotNull(V3Models::class.java.getResourceAsStream("/v3-$name.txt")).use { it.readBytes() }
            require(MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }==hash)
            return data.decodeToString().trim().lines()
        }
        val bundled by lazy {
            runCatching {
                val f=resource("tree","451849bc20fb9c410b37ad8b19066b4ff6b25aafd598f6918ca60704d49ab35b").iterator()
                require(f.next()=="ST3 trees 1")
                val bias=f.next().toDouble()
                val forest=List(60) { List(f.next().toInt()) { f.next().split(' ').map(String::toDouble).toDoubleArray() } }
                val lines=resource("gru","6b77f3dc958dec9fe6a2b648bfa00db300759bb1f517f266a0cbbf07e418274f")
                require(lines[0]=="ST3 1 10 12" && lines[1]=="gap duration distance same offset previousOffset returnDistance previousGap dx dy")
                val weights=lines.drop(2).map { it.split(' ').map(String::toDouble).toDoubleArray() }
                require(weights.map { it.size } == listOf(360,432,36,36,12,1))
                V3Models(forest,bias,weights)
            }.getOrNull()
        }
    }

    fun tree(x:DoubleArray):Double {
        var score=bias
        for(nodes in trees) {
            var node=nodes.first()
            while(node[5]==0.0) {
                val goLeft=x[node[0].toInt()].toFloat().toDouble()<=node[1]
                node=nodes[node[if(goLeft) 2 else 3].toInt()]
            }
            score+=node[4]
        }
        return sigmoid(score)
    }

    fun recurrent(x:DoubleArray,h:DoubleArray):Double {
        fun project(row:Int,a:DoubleArray,w:Int,b:Int):Double {
            var z=gru[b][row]
            for(j in a.indices) z+=a[j]*gru[w][row*a.size+j]
            return z
        }
        fun gate(i:Int)=sigmoid(project(i,x,0,2)+project(i,h,1,3))
        val next=DoubleArray(12) { i ->
            val candidate=tanh(project(i+24,x,0,2)+gate(i)*project(i+24,h,1,3))
            candidate+gate(i+12)*(h[i]-candidate)
        }
        next.copyInto(h)
        return sigmoid(project(0,h,4,5))
    }
}
