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

    internal fun prefix(w:String)=w in prefixes
    internal fun frequencyCost(w:String)=costs[w]
    internal fun neighbors(k:Char)=near.getValue(k)
    fun known(w:String)=w in costs || Language.protect(w)
    fun likelyDouble(text:String,key:Char):Boolean? {
        val current=text.substringAfterLast(' ').substringAfterLast('\n')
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

    /** Only one adjacent substitution, optionally combined with one duplicate.
     * Do not expand unknown strings, invent missing letters or rewrite a known prefix. */
    internal fun repairLanding(word:String,repeats:Boolean):String? {
        if(word.length !in 4..12 || word in prefixes || known(word)) return null
        val candidate=correction(word,allowShortPair=true) ?: return null
        fun fits(input:String):Boolean {
            if(input.length!=candidate.length) return false
            val changes=input.indices.filter { input[it]!=candidate[it] }
            return changes.isEmpty() || changes.size==1 &&
                candidate[changes.first()] in near.getValue(input[changes.first()])
        }
        if(fits(word)) return candidate
        if(!repeats || word.length!=candidate.length+1) return null
        return candidate.takeIf { word.indices.any { i ->
            i>0 && word[i]==word[i-1] && fits(word.removeRange(i,i+1))
        } }
    }

    /** High-specificity repairs that need no word boundary. */
    internal fun immediate(raw:String,repeats:Boolean):String? {
        if(raw.length !in 4..18 || known(raw) || raw.toSet().size<3 || raw.windowed(4).any { it.toSet().size==1 }) return null
        val choices=mutableSetOf<String>()
        for(i in 1..raw.lastIndex) {
            val candidate=if(raw[i]==raw[i-1]) {
                if(!repeats || raw.length<5) continue
                raw.removeRange(i,i+1)
            } else raw.replaceRange(i-1,i+1,"${raw[i]}${raw[i-1]}")
            if(candidate in costs) choices+=candidate
        }
        return choices.singleOrNull()
    }

    fun correction(word: String): String? = correction(word,false)
    private fun correction(word:String,allowShortPair:Boolean):String? {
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
            if(duplicate && word.length>=(if(allowShortPair) 5 else 6)) {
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
class WordBuffer(private val sentence:Boolean=false) {
    private val locations=mutableListOf<Point?>()
    fun evidence()=locations.toList()
    var text = ""
        private set
    var eligible = true
        private set
    fun reset(allow: Boolean = true) { text=""; locations.clear(); eligible=allow }
    fun replace(value:String) {
        val unchanged=text.commonPrefixWith(value).length
        val suffix=text.commonSuffixWith(value).length.coerceAtMost(minOf(text.length,value.length)-unchanged)
        val old=locations.toList()
        reset()
        if(sentence && Composition.supported(value)) {
            text=value
            repeat(value.length) { i ->
                locations+=when {
                    i<unchanged -> old[i]
                    i>=value.length-suffix -> old[old.size-value.length+i]
                    else -> null
                }
            }
            return
        }
        value.forEachIndexed { i,k -> append(k,when {
            i<unchanged -> old[i]
            i>=value.length-suffix -> old[old.size-value.length+i]
            else -> null
        }) }
    }
    fun append(c: Char,point:Point?=null) {
        if(sentence) {
            if(!eligible || !Composition.supported(text+c)) { reset(false); return }
            text+=c
            locations+=point
            return
        }
        val allowed=when(c) {
            ' ' -> text.isNotEmpty() && ' ' !in text
            '.' -> text.isNotEmpty() && !text.endsWith(' ')
            else -> c in 'a'..'z'
        }
        if(!eligible || !allowed || (c!=' ' && text.substringAfterLast(' ').length>=20)) reset(false)
        else { text += c; locations+=point }
    }
}
