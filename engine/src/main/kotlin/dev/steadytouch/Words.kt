package dev.steadytouch

/** Candidate generation is restricted to nearby keys, bounce errors and inversions. */
class Words(lines: Sequence<String>) {
    private val costs = HashMap<String,Int>(40000)
    private val doubles=HashSet<String>()
    private val prefixes=HashSet<String>()
    private val bigrams=IntArray(26*26)
    fun transition(prefix:String,key:Char):Double {
        val prev=prefix.lastOrNull() ?: return 0.0
        val count=bigrams[(prev-'a')*26+(key-'a')]
        return .035*kotlin.math.ln(1.0+count)
            .coerceAtMost(6.0)*-1
    }
    private val near = centers.mapValues { (key, origin) ->
        centers.filter { (k,point) -> k != key && (point-origin).squared < 2.01 }.keys
    }
    init {
        lines.filterNot { it.startsWith('#') }.forEach { line ->
            val split=line.indexOf(' ')
            if(split>0) {
                val w=line.substring(0,split)
                if(w.any { it !in centers }) return@forEach
                for(i in 1 until w.length) bigrams[(w[i-1]-'a')*26+(w[i]-'a')]++
                costs[w]=line.substring(split+1).toInt()
                for(i in w.indices) {
                    prefixes.add(w.substring(0,i+1))
                    if(i>=2 && w[i]==w[i-1]) doubles.add(w.substring(0,i))
                }
            }
        }
    }

    fun known(w:String)=w in costs || Language.protect(w)
    fun likelyDouble(text:String,key:Char):Boolean? {
        val current=text.substringAfterLast(' ')
        if(current.lastOrNull()!=key) return null
        return current in doubles
    }

    // Beam search over dictionary prefixes. Each tap may produce a nearby key,
    // continue the same intended letter or be an extra contact. Suggestions only.
    fun suggestion(input:String):String? {
        if(input.length !in 4..16 || known(input) || input.any { it !in centers } ||
            input.toSet().size<3) return null
        var beam=mapOf("" to 0.0)
        for((index,key) in input.withIndex()) {
            val next=HashMap<String,Double>()
            fun add(s:String, score:Double) {
                if(score<5.0 && score<(next[s] ?: Double.MAX_VALUE)) next[s]=score
            }
            for((prefix,score) in beam) {
                val last=prefix.lastOrNull()
                val previous=input.getOrNull(index-1)
                val around=near.getValue(key)
                val skip=when {
                    last==key -> .11
                    last in around && (previous==last || previous in around) -> .43
                    else -> 1.18
                }
                add(prefix,score+skip)
                fun emit(c:Char, penalty:Double) {
                    val candidate=prefix+c
                    if(candidate in prefixes) add(candidate,score+penalty)
                    if(prefix in doubles) {
                        val doubled=prefix+last+c
                        if(doubled in prefixes) add(doubled,score+penalty+.54)
                    }
                }
                emit(key,0.0)
                for(c in around) emit(c,.68)
            }
            beam=next.entries.sortedBy { it.value }.take(48).associate { it.key to it.value }
        }
        return beam.entries.mapNotNull { (w,score) ->
            val frequency=costs[w] ?: return@mapNotNull null
            if(w.length<3 || score>input.length*.48) null else w to score+frequency*.004
        }.minByOrNull { it.second }?.first
    }

    fun correction(word: String): String? {
        if(word.length !in 4..20 || word.any { it !in 'a'..'z' } || known(word)) return null
        // Long expressive stretches such as "hiiii" and repeated test letters are deliberate until proven otherwise.
        if(word.toSet().size < 3 || word.indices.any { i -> i>=3 && (1..3).all { word[i-it]==word[i] } }) return null
        var best=""
        var first=Double.MAX_VALUE
        var runner=Double.MAX_VALUE
        fun offer(candidate:String,penalty:Double) {
            val freq=costs[candidate] ?: return
            val score=penalty + freq*.002
            if(candidate==best) { first=minOf(first,score); return }
            if(score<first) { runner=first; first=score; best=candidate }
            else runner=minOf(runner,score)
        }
        for(i in word.indices) {
            val key=word[i]
            val left=word.substring(0,i)
            val right=word.substring(i+1)
            val duplicate=i>0 && key==word[i-1]
            if(duplicate) {
                val triple = word.getOrNull(i-2)==key || word.getOrNull(i+1)==key
                offer(left+right, if(triple) .24 else .95)
            }
            if (!duplicate && right.firstOrNull()!=key) offer(left+key+key+right,.42)
            if(i>0 && !duplicate) offer(word.substring(0,i-1)+key+word[i-1]+right,.61)
            for(k in near.getValue(key)) {
                val penalty=.56
                offer(left+k+right,penalty)
            }
            if(duplicate && word.length>=6) {
                // A second error can be a neighboring key elsewhere in the same word.
                val reduced=left+right
                for(j in reduced.indices) for(k in near.getValue(reduced[j]))
                    offer(reduced.substring(0,j)+k+reduced.substring(j+1),1.0)
            }
        }
        return best.takeIf { it.isNotEmpty() && first <= 2.04 && runner-first >= .125 }
    }
}

/** Text exists only while we own this composition. Never read surrounding app text. */
class WordBuffer {
    private val locations=mutableListOf<Point?>()
    fun evidence()=locations.toList()
    var text = ""
        private set
    var eligible = true
        private set
    fun reset(allow: Boolean = true) { text=""; locations.clear(); eligible=allow }
    fun append(c: Char,point:Point?=null) {
        val allowed=when(c) {
            ' ' -> text.isNotEmpty() && ' ' !in text
            '.' -> text.isNotEmpty() && !text.endsWith(' ')
            else -> c in 'a'..'z'
        }
        if(!eligible || !allowed || (c!=' ' && text.substringAfterLast(' ').length>=20)) reset(false)
        else { text += c; locations+=point }
    }
}
