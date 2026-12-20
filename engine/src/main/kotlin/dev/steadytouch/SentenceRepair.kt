package dev.steadytouch

/** Revisit consecutive uncertain words together at separators. Only transient
 * evidence from the active composition is used, never the editor's history. */
internal class SentenceRepair(private val vocabulary:()->List<String> = {emptyList()}) {
    private data class Slot(val shown:String,val candidates:Map<String,Double>,val noisy:Boolean,val original:String=shown)
    private val slots=linkedMapOf<Int,Slot>()
    private val tokens=Regex("[a-z]+")
    private val pairs=PhraseRescue.pairs.map { it.first() to it.last() }.toSet()
    private val short="a i am an as at be by do go he hi if in is it me my no of on or so to up us we ok oh".split(' ').toSet()
    fun clear()=slots.clear()
    fun noisy()=slots.values.toList().takeLast(4).count { it.noisy }>=2

    // Explore multiple stray contacts without enumerating deletion subsets.
    // Dictionary prefixes prune every step. A skipped key must be close to a
    // retained letter or to the following contact.
    private fun align(raw:String,words:Words,offer:(String,Double)->Unit) {
        var paths=mapOf("" to 0.0)
        for((i,c) in raw.withIndex()) {
            val near=words.neighbors(c)
            val next=mutableMapOf<String,Double>()
            fun add(prefix:String,cost:Double) {
                if(cost<=1.55 && cost<(next[prefix] ?: 2.0)) next[prefix]=cost
            }
            for((prefix,cost) in paths) {
                val emitted=prefix+c
                if(words.prefix(emitted)) add(emitted,cost)
                val anchor=prefix.lastOrNull()
                if(anchor==c) add(prefix,cost+.1)
                else if(anchor in near || raw.getOrNull(i+1) in near) {
                    val returnTrip=anchor!=null && raw.getOrNull(i+1)==anchor
                    add(prefix,cost+if(returnTrip) .24 else .48)
                }
            }
            if(next.isEmpty()) return
            paths=if(next.size<=24) next else next.entries.sortedBy { it.value }.take(24).associate { it.toPair() }
        }
        for((w,cost) in paths) if(w.length>=4 && w.length*2>=raw.length && w!=raw) offer(w,cost)
    }

    internal fun candidates(raw:String,words:Words):Map<String,Double> {
        if(raw.length !in 3..20 || raw in short || words.known(raw) || raw.toSet().size<2 ||
            raw.windowed(4).any { it.toSet().size==1 }) return emptyMap()
        val costs=mutableMapOf<String,Double>()
        fun offer(w:String,penalty:Double) {
            val frequency=words.frequencyCost(w) ?: if(w in short) 310 else return
            if(SentenceContext.protected(w) || frequency>510) return
            val cost=penalty+frequency*.0035
            if(cost<(costs[w] ?: 10.0)) costs[w]=cost
        }
        if(raw.length>=6) align(raw,words,::offer)
        val grouped=buildString { for(c in raw) if(lastOrNull()!=c) append(c) }
        for(s in listOf(raw,grouped).distinct()) {
            val base=(raw.length-s.length)*.09
            if(s!=raw) offer(s,base)
            for(i in s.indices) {
                val near=words.neighbors(s[i])
                val left=s.getOrNull(i-1)
                val right=s.getOrNull(i+1)
                if(left==s[i] || right==s[i]) offer(s.removeRange(i,i+1),base+.12)
                else if(left in near || right in near) offer(s.removeRange(i,i+1),base+.46)
                if(i>=2 && s[i]==s[i-2] && left in near)
                    offer(s.removeRange(i-1,i+1),base+.31)
                if(s.length<3) continue
                for(k in near) offer(s.replaceRange(i,i+1,k.toString()),base+.72)
                if(i>0) offer(s.replaceRange(i-1,i+1,"${s[i]}${s[i-1]}"),base+.61)
            }
            // An omission needs a word boundary and enough surviving letters.
            if(s.length in 3..12 && !words.prefix(s)) for(i in 0..s.length) {
                val prefix=s.take(i)
                if(i>0 && !words.prefix(prefix)) break
                for(c in 'a'..'z') if(words.prefix(prefix+c)) offer(prefix+c+s.drop(i),base+.93)
            }
        }
        return costs.entries.sortedBy { it.value }.take(6).associate { it.toPair() }
    }

    // In a noisy passage a completed word may already be visible among
    // near-key excursions. Never grow a partial word before a separator.
    fun live(raw:String,shown:String,words:Words):String? {
        if(raw.length !in 5..18 || !noisy() || words.known(raw) || words.prefix(raw) ||
            words.known(shown) || words.prefix(shown) || raw.toSet().size<4 ||
            raw.windowed(4).any { it.toSet().size==1 }) return null
        val options=mutableListOf<Pair<String,Double>>()
        align(raw,words) { w,cost ->
            val freq=words.frequencyCost(w)
            if(freq!=null && freq<=490 && !SentenceContext.protected(w))
                options+=w to cost+freq*.0035
        }
        val ranked=options.sortedBy { it.second }
        val best=ranked.firstOrNull() ?: return null
        if(best.second>2.2 || (ranked.getOrNull(1)?.second ?: 3.0)-best.second<.42) return null
        return best.first
    }

    private fun split(raw:String,words:Words):String? {
        if(raw.length !in 7..20 || words.known(raw) || words.prefix(raw)) return null
        val options=mutableSetOf<String>()
        fun common(w:String)=!SentenceContext.protected(w) && (words.frequencyCost(w) ?: 999)<=410
        for(i in 3..raw.length-3) {
            val left=raw.take(i)
            val right=raw.drop(i)
            if(common(left) && common(right)) options+="$left $right"
        }
        return options.singleOrNull()
    }

    fun repair(text:String,observed:String,words:Words,protected:Int):String {
        val spans=tokens.findAll(text).toList()
        val last=spans.lastIndex
        if(last<0 || spans[last].range.last!=text.lastIndex) return text
        val start=maxOf(protected,Composition.start(text))
        slots.keys.removeAll { i -> i>=last || i<last-5 || spans[i].range.first<start || spans[i].value!=slots[i]?.shown }
        if(spans[last].range.first<start) return text
        val shown=spans[last].value
        val saved=vocabulary().flatMap { it.split(' ') }.toSet()
        val known=shown in short || words.known(shown) || shown in saved || SentenceContext.protected(shown)
        if(!known && shown!=observed && observed.length>=3 && words.known(observed) &&
            !SentenceContext.protected(shown)) {
            slots[last]=Slot(observed,emptyMap(),false)
            return text.dropLast(shown.length)+observed
        }
        val noisy=observed!=shown || (!known && !words.known(observed) && observed.length>=3)
        val choices=if(known || words.known(observed) || observed in short) emptyMap() else candidates(observed,words)
        slots[last]=Slot(shown,choices,noisy,observed)
        if(!noisy()) return text
        if(!known && observed.length in 6..18 && !words.known(observed) &&
            !words.prefix(observed) && observed.toSet().size>=4 && observed.windowed(4).none { it.toSet().size==1 }) {
            val proposal=SequenceRepair.decode(observed)
            if(proposal!=null && proposal.length in 4 until observed.length && proposal !in saved &&
                !SentenceContext.protected(proposal) && (words.frequencyCost(proposal) ?: 999)<=435) {
                // Demand physical support for every deletion, never invent text.
                var j=0
                var valid=true
                for(c in observed) {
                    if(c==proposal.getOrNull(j)) j++
                    else if(c!=proposal.getOrNull(j-1) && proposal.getOrNull(j-1) !in words.neighbors(c) &&
                        proposal.getOrNull(j) !in words.neighbors(c)) valid=false
                }
                if(valid && j==proposal.length && observed.length<=2*j) {
                    val cost=choices[proposal]?.minus(.18) ?: (words.frequencyCost(proposal)!!*.0035+.83)
                    slots[last]=Slot(shown,choices+(proposal to cost),true,observed)
                }
            }
        }
        val result=StringBuilder(text)
        val fixes=mutableMapOf<Int,String>()
        for((i,slot) in slots) {
            if(slot.candidates.isEmpty()) continue
            // Score both sides, including plausible readings of a noisy neighbor.
            fun support(j:Int,word:String):Double {
                val other=spans.getOrNull(j) ?: return 0.0
                if(other.range.first<start || spans[maxOf(i,j)].range.first-spans[minOf(i,j)].range.last!=2) return 0.0
                fun matches(w:String)=(if(j<i) w to word else word to w) in pairs
                if(matches(other.value)) return .85
                if(slots[j]?.candidates?.keys?.take(2)?.any(::matches)==true) return .52
                return 0.0
            }
            val ranked=slot.candidates.map { (w,cost) ->
                val left=support(i-1,w)
                val right=support(i+1,w)
                val rival=slot.candidates.filterKeys { it!=w }.values.minOrNull() ?: 3.0
                val score=NeuralRepair.score(NeuralRepair.features(slot.original,w,cost,
                    words.frequencyCost(w) ?: 310,left,right,rival-cost))
                w to (cost-left-right+(.5-score)*.84)
            }.sortedBy { it.second }
            val (w,score)=ranked.first()
            if(score>2.38 || (ranked.getOrNull(1)?.second ?: 3.0)-score<.32) continue
            val unsupported=support(i-1,w)+support(i+1,w)==0.0
            if(words.prefix(slot.shown) && slot.shown.length>=4 && unsupported) continue
            if(w.length<3 && unsupported && slot.shown.toSet().size>2) continue
            fixes[i]=w
        }
        // A literal dictionary word is frozen unless the user explicitly
        // supplied the entire three-word context and a nearby slip fits.
        for(i in slots.keys) {
            if(i==0 || i==last || i in fixes) continue
            val raw=spans[i].value
            if(raw.length<3 || raw in saved || SentenceContext.protected(raw)) continue
            val match=vocabulary().flatMap { it.split(' ').windowed(3) }.filter { (l,w,r) ->
                l==spans[i-1].value && r==spans[i+1].value && w.length==raw.length &&
                    !SentenceContext.protected(w) && w.indices.count { w[it]!=raw[it] }==1 &&
                    w.indices.all { w[it]==raw[it] || w[it] in words.neighbors(raw[it]) }
            }.map { it[1] }.distinct().singleOrNull()
            if(match!=null && spans[i+1].range.last-spans[i-1].range.first+1==
                spans[i-1].value.length+raw.length+spans[i+1].value.length+2) fixes[i]=match
        }
        if(!known && last !in fixes && !words.known(observed)) {
            val pair=split(shown,words)
            if(pair!=null) fixes[last]=pair
        }
        for((i,w) in fixes.entries.sortedByDescending { it.key }) {
            val range=spans[i].range
            result.replace(range.first,range.last+1,w)
            slots[i]=Slot(w.substringBefore(' '),emptyMap(),true)
        }
        return result.toString()
    }
}
