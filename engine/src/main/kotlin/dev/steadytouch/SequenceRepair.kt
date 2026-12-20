package dev.steadytouch

import java.io.DataInputStream
import kotlin.math.*

/** Bidirectional GRU encoder with two CTC frames per contact. A decoded
 * string is a candidate only. No direct UI, persistence or editing access. */
object SequenceRepair {
    private const val letters="_ abcdefghijklmnopqrstuvwxyz"
    private fun read(path:String,sentence:Boolean)=
        runCatching {
            DataInputStream(checkNotNull(javaClass.getResourceAsStream(path)).buffered()).use { stream ->
                if(sentence) require(stream.readInt()==0x53543133)
                val arrays=listOf(560,2400,4800,120,120,2400,4800,120,120,4480,56).map { n ->
                    FloatArray(n){ stream.readFloat().also { require(it.isFinite()) } }
                }
                require(stream.read()==-1)
                arrays
            }
        }.getOrNull()
    private val model by lazy { read("/sequence-v9.bin",false) }
    private val context by lazy { read("/context-gru.bin",true) }
    private val severe by lazy { read("/drift-v29.bin",true) }
    internal fun severe(raw:String):Array<FloatArray>? =
        severe?.let { if(raw.length in 1..192 && raw.all { c -> c==' ' || c in 'a'..'z' }) scores(raw,it) else null }
    private val displaced by lazy { read("/all-v30.bin",true) }
    internal fun displaced(raw:String):Array<FloatArray>? =
        displaced?.let { if(raw.length in 1..192 && raw.all { c -> c==' ' || c in 'a'..'z' }) scores(raw,it) else null }
    fun load()=model!=null
    fun sentenceReady()=context!=null
    internal fun sentence(raw:String):Array<FloatArray>? =
        context?.let { if(raw.length in 1..192 && raw.all { c -> c==' ' || c in 'a'..'z' }) scores(raw,it) else null }
    private fun scores(raw:String,w:List<FloatArray>):Array<FloatArray> {
        val states=Array(raw.length){ FloatArray(80) }
        fun dot(matrix:FloatArray,row:Int,x:FloatArray,len:Int,offset:Int=0):Float {
            var sum=0f
            var k=row*len
            for(j in 0 until len) sum+=matrix[k++]*x[offset+j]
            return sum
        }
        for(direction in 0..1) {
            val base=direction*4+1
            val h=FloatArray(40)
            val a=FloatArray(120)
            val b=FloatArray(120)
            for(i in if(direction==0) raw.indices else raw.indices.reversed()) {
                val off=letters.indexOf(raw[i])*20
                for(k in 0..119) {
                    a[k]=dot(w[base],k,w[0],20,off)+w[base+2][k]
                    b[k]=dot(w[base+1],k,h,40)+w[base+3][k]
                }
                for(k in 0..39) {
                    val r=1f/(1f+exp(-a[k]-b[k]))
                    val z=1f/(1f+exp(-a[k+40]-b[k+40]))
                    val n=tanh(a[k+80]+r*b[k+80])
                    h[k]=n+z*(h[k]-n)
                    states[i][direction*40+k]=h[k]
                }
            }
        }
        return Array(raw.length) { i -> FloatArray(56) { k -> dot(w[9],k,states[i],80)+w[10][k] } }
    }
    fun decode(raw:String):String? {
        val w=model ?: return null
        if(raw.length !in 1..48 || raw.any { it !in letters || it=='_' }) return null
        val states=scores(raw,w)
        var previous=0
        return buildString {
            for(state in states) for(frame in 0..1) {
                val best=letters.indices.maxBy { k ->
                    val row=k+frame*28
                    state[row]
                }
                if(best!=0 && best!=previous) append(letters[best])
                previous=best
            }
        }
    }
}
