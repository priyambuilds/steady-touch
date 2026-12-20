package dev.steadytouch

import java.io.DataInputStream

/** Immutable aggregate counts. No user input is added to these tables. */
class ContextCounts private constructor(input:DataInputStream) {
    private val ids=HashMap<String,Int>()
    private val counts:IntArray
    private val keys:LongArray
    private val values:IntArray
    init {
        require(input.readInt()==0x53543133)
        val n=input.readInt().also { require(it in 1..65535) }
        val m=input.readInt().also { require(it in 1..250000) }
        counts=IntArray(n+1)
        for(i in 1..n) {
            ids[input.readUTF()]=i
            counts[i]=input.readUnsignedShort()
        }
        keys=LongArray(m)
        values=IntArray(m)
        for(i in keys.indices) {
            keys[i]=input.readLong()
            require(i==0 || keys[i]>keys[i-1])
            values[i]=input.readUnsignedShort()
        }
    }
    fun id(w:String)=ids[w] ?: 0
    fun count(w:String)=counts[id(w)]
    private fun get(kind:Long,a:Int,b:Int,c:Int=0):Int {
        if(a==0 || b==0 || (kind==2L && c==0)) return 0
        val k=(kind shl 48) or (c.toLong() shl 32) or (b.toLong() shl 16) or a.toLong()
        val i=keys.binarySearch(k)
        return if(i<0) 0 else values[i]
    }
    fun pair(a:Int,b:Int)=get(1,a,b)
    fun triple(a:Int,b:Int,c:Int)=get(2,a,b,c)
    fun related(a:Int,b:Int)=get(3,minOf(a,b),maxOf(a,b))
    companion object {
        val model by lazy {
            runCatching {
                DataInputStream(checkNotNull(ContextCounts::class.java.getResourceAsStream("/context-en.bin")).buffered())
                    .use { ContextCounts(it) }
            }.getOrNull()
        }
        val available get()=model!=null
    }
}
