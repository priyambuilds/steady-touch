package dev.steadytouch
import java.io.DataInputStream
import kotlin.math.*

/** Immutable CPU inference. Only the review worker calls this during typing. */
object FlowModel {
    private const val alphabet="_ abcdefghijklmnopqrstuvwxyz"
    private class Layer(stream:DataInputStream,val cols:Int,rows:Int){
        val matrix=FloatArray(rows*cols){stream.readFloat().also{require(it.isFinite())}}
        val bias=FloatArray(rows){stream.readFloat().also{require(it.isFinite())}}
        fun run(x:FloatArray)=FloatArray(bias.size){i->
            var s=bias[i]
            var j=i*cols
            for(k in x.indices)s+=matrix[j++]*x[k]
            s
        }
        fun normalize(x:FloatArray,y:FloatArray):FloatArray{
            for(i in x.indices)x[i]+=y[i]
            val mean=x.sum()/48
            var v=0f
            for(a in x)v+=(a-mean)*(a-mean)
            val scale=1f/sqrt(v/48+1e-5f)
            return FloatArray(48){(x[it]-mean)*scale*matrix[it]+bias[it]}
        }
    }
    private class Block(s:DataInputStream){
        val qkv=Layer(s,48,144)
        val project=Layer(s,48,48)
        val norm=Layer(s,1,48)
        val up=Layer(s,48,96)
        val down=Layer(s,96,48)
        val post=Layer(s,1,48)
        fun run(x:Array<FloatArray>):Array<FloatArray>{
            val q=Array(x.size){qkv.run(x[it])}
            val scores=FloatArray(x.size)
            return Array(x.size){i->
                val a=FloatArray(48)
                for(h in 0..2){
                    val offset=when(h){0-> -1;1->1;else->0}
                    val start=h*16
                    var peak=Float.NEGATIVE_INFINITY
                    for(j in q.indices){
                        var t=0f
                        for(k in start until start+16)t+=q[i][k]*q[j][48+k]
                        scores[j]=t*.25f-abs(i-j-offset)*(if(h==2).15f else 1.7f)
                        peak=max(peak,scores[j])
                    }
                    var total=0f
                    for(j in q.indices){scores[j]=exp(scores[j]-peak);total+=scores[j]}
                    for(j in q.indices){
                        val p=scores[j]/total
                        for(k in start until start+16)a[k]+=p*q[j][96+k]
                    }
                }
                val z=norm.normalize(x[i],project.run(a))
                val r=up.run(z)
                for(k in r.indices)r[k]=max(0f,r[k])
                post.normalize(z,down.run(r))
            }
        }
    }
    private class Net(s:DataInputStream){
        val emb=Array(28){FloatArray(48){s.readFloat().also{require(it.isFinite())}}}
        val blocks=List(2){Block(s)}
        val out=Layer(s,48,56)
    }
    private val net by lazy { runCatching {
        DataInputStream(requireNotNull(javaClass.getResourceAsStream("/flow33.bin")).buffered()).use {
            require(it.readInt()==0x53543333)
            Net(it).also{_->require(it.read()==-1)}
        }
    }.getOrNull() }
    internal fun logits(raw:String):Array<FloatArray>?{
        if(raw.length !in 1..192 || raw.any{alphabet.indexOf(it)<1})return null
        val model=net ?: return null
        var x=Array(raw.length){model.emb[alphabet.indexOf(raw[it])].copyOf()}
        for(b in model.blocks)x=b.run(x)
        return Array(raw.length){model.out.run(x[it])}
    }
    fun decode(raw:String):String?{
        val scores=logits(raw) ?: return null
        return buildString {
            for(row in scores)for(base in listOf(0,28)){
                val best=alphabet.indices.maxBy{row[base+it]}
                if(best!=0)append(alphabet[best])
            }
        }
    }
}
