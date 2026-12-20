package dev.steadytouch

import kotlin.math.*

/** Only within a session. Track pointing drift, not a medical or handedness label. */
class AdaptiveContext {
    private data class Zone(var residual:Point=Point(0.0,0.0),var count:Int=0)
    private val zones=Array(7){Zone()}
    private val regions=Array(21){Zone()}
    private var conflicts=0
    private var lastTime=0L
    val unfamiliar get()=conflicts>=6
    fun localShift(key:Char):Point {
        val z=regions[zone*3+(centers.getValue(key).x/3.4).toInt()]
        return if(unfamiliar) Point(0.0,0.0) else if(z.count>=8) shift*.6+z.residual*.2 else shift
    }
    private var previous:Tap?=null
    private var previousDelta=Point(0.0,0.0)
    private var offset=Point(0.0,0.0)
    private var observed=0
    var instability=0.0
        private set
    var zone=1
        private set
    val shift get()=zones[zone].let {
        if(it.count<5) Point(0.0,0.0) else it.residual*.48
    }
    fun boundary() { previous=null; previousDelta=Point(0.0,0.0); instability*=.55 }
    fun observe(t:Tap,p:Profile,risk:Double) {
        val prev=previous
        if((prev!=null && t.down-prev.up !in 0..2400) || t.down-lastTime>15000) {
            instability=0.0; observed=0; offset=Point(0.0,0.0); zone=1
            zones.indices.forEach { zones[it]=Zone() }
            regions.indices.forEach { regions[it]=Zone() }
            conflicts=0
            previous=null
        }
        if(previous!=null && prev!=null) {
            val delta=t.at(1)-prev.at(1)
            val rapid=t.down-prev.up in 0..195
            val reversing=delta.x*previousDelta.x+delta.y*previousDelta.y < -.045
            val jitter=when {
                rapid && delta.squared<.46 && reversing -> 1.0
                rapid && delta.squared<.25 -> .87
                t.trace.reversals>1 -> .68
                else -> 0.0
            }
            instability=.68*instability+.32*jitter
            previousDelta=delta
        }
        lastTime=t.up
        previous=t
        val error=t.at(p.mode)-centers.getValue(t.key)-p.offset(t.key)
        if(p.spread.isNotEmpty() && risk<.18 && instability<.34) {
            conflicts=(conflicts+if(error.squared>.16) 1 else -1).coerceIn(0,10)
        }
        if(risk>.18 || error.squared>.16 || instability>.34 || t.trace.reversals>1) return
        offset=offset*.78+error*.22
        observed++
        if(observed>=5) zone=when {
            t.posture in 1..4 -> 2+t.posture
            zone>2 -> 1
            offset.x<-.1 -> 0
            offset.x>.1 -> 2
            abs(offset.x)<.05 -> 1
            else -> zone
        }
        val z=zones[zone]
        z.residual=z.residual*.82+error*.18
        z.count++
        val region=regions[zone*3+(centers.getValue(t.key).x/3.4).toInt()]
        region.residual=region.residual*.8+error*.2
        region.count++
    }
}

/** Built-in Romanized words and names are kept literal. User phrases are explicit shortcuts. */
object Language {
    private val protected=("priyam sreyash shreyash ashish sayan rahul priya aman riya neha akash arjun aditya "+
        "bhai kal aaj milte hai hain main mein mera meri mujhe thoda time lagega nahi nhi haan "+
        "ghar pahuch gaya gayi kya kar rahe raha rahi kaise kaha kahan ho chal theek thik "+
        "tum aap dost achha accha baad abhi milenge jaldi aana ruk ja yaar chai chalo").split(' ').toSet()
    private val common=listOf("i will reach home soon","i am on my way","i need a minute","please call me",
        "please give me a minute","thank you","see you soon","call me later","i will call you later",
        "mujhe thoda time lagega","kal milte hai","bhai kaha hai","ghar pahuch gaya","thoda ruk ja",
        "main ghar aa raha hu","kaise ho","good morning","good night")
    // Next-word priors only. Never generate untyped words from a completion here.
    private val followers by lazy {
        val index=mutableMapOf<List<String>,MutableSet<String>>()
        for(line in common) {
            val words=line.split(' ')
            for(i in 1..words.lastIndex) for(n in 1..minOf(3,i))
                index.getOrPut(words.subList(i-n,i)) { mutableSetOf() }.add(words[i])
        }
        index
    }
    internal fun expected(history:List<String>):Set<String> {
        if(history.isEmpty()) return emptySet()
        for(n in minOf(3,history.size) downTo 1) {
            val prefix=history.takeLast(n)
            val matches=mutableSetOf<String>()
            for(i in n..history.lastIndex)
                if(history.subList(i-n,i)==prefix) matches+=history[i]
            matches+=followers[prefix].orEmpty()
            if(matches.isNotEmpty()) return matches
        }
        return emptySet()
    }
    fun protect(w:String)=w.lowercase() in protected
    fun completion(prefix:String,custom:List<String> = emptyList()):String? {
        if(prefix.length<4 || prefix.isBlank() || prefix.any { it !in 'a'..'z' && it!=' ' }) return null
        return (custom+common).firstOrNull { it.startsWith(prefix) && it.length>=prefix.length+2 }
    }
    // Align candidate characters with observed coordinates. The original always costs zero.
    fun penalty(raw:String,candidate:String,points:List<Point?>):Double {
        if(raw==candidate || points.size!=raw.length) return 0.0
        var prev=DoubleArray(raw.length+1) { it*1.35 }
        for((i,k) in candidate.withIndex()) {
            val next=DoubleArray(prev.size)
            next[0]=(i+1)*1.35
            for(j in raw.indices) {
                val a=centers[raw[j]]
                val b=centers[k]
                val point=points[j]
                val change=when {
                    k==raw[j] -> 0.0
                    a==null || b==null -> 4.0
                    point==null -> .4
                    else -> ((point-b).squared-(point-a).squared).coerceIn(0.0,2.5)*1.4
                }
                val bounce=j>0 && raw[j]==raw[j-1]
                next[j+1]=minOf(prev[j]+change,prev[j+1]+1.35,next[j]+if(bounce) .18 else 1.35)
            }
            prev=next
        }
        return prev.last()
    }
    fun candidates(input:String,words:Words):List<String> {
        if(input.length !in 4..72 || input.any { it !in 'a'..'z' && it!=' ' }) return listOf(input)
        val tokens=input.split(' ')
        if(tokens.any { it.isEmpty() } || tokens.size>12) return listOf(input)
        fun repair(t:String):String {
            if(protect(t) || words.known(t)) return t
            val reduced=t.replace(Regex("(.)\\1+"),"$1")
            if(protect(reduced)) return reduced
            return words.correction(t) ?: words.suggestion(t)?.takeIf { editDistance(t,it)<=2 } ?: t
        }
        val best=tokens.map(::repair)
        val fixes=tokens.indices.filter { best[it]!=tokens[it] }
        val paired=SentenceAssist.propose(input,words)?.takeIf { suggestion ->
            suggestion.split(' ').size==tokens.size && !suggestion.startsWith(input) &&
                SentenceAssist.supported(suggestion)
        }
        return buildList {
            add(input)
            if(fixes.isNotEmpty()) add(best.joinToString(" "))
            if(paired!=null) add(paired)
            if(fixes.size>1) for(i in fixes.take(2)) {
                add(tokens.mapIndexed { j,w -> if(j==i) best[j] else w }.joinToString(" "))
            }
        }.distinct()
    }
}
