package dev.steadytouch

/** Only text typed into an uninterrupted, owned composition is eligible. */
object Composition {
    const val LIMIT=1024
    fun supported(s:String)=s.length in 1..LIMIT && !s.first().isWhitespace() && "   " !in s &&
        s.all { it in 'a'..'z' || it in " .?!\n" } && s.substringAfterLast(' ').substringAfterLast('\n').length<=40
    // A blank line explicitly seals the preceding paragraph.
    fun start(s:String):Int = s.lastIndexOf("\n\n").let { if(it<0)0 else it+2 }
}

/** Optional asynchronous sentence ranking. The callback can only supply evidence
 * for a later key. It has no editor or commit capability. */
fun interface SentenceVerifier {
    fun check(options:List<String>,done:(String?)->Unit)
}

internal class SentenceContext(val verifier:SentenceVerifier?=null,private val phrases:()->List<String> ={ emptyList() }) {
    private data class Choice(val raw:String,val candidates:List<String>,val stem:String?)
    private val fallback=SentenceRepair()
    private val pending=mutableMapOf<Int,Choice>()
    private var generation=0
    private var verified:Pair<String,String>?=null
    private var expected=""
    fun reset() { pending.clear(); generation++; verified=null; expected="" }

    private val token=Regex("[a-z]+")
    private fun alternatives(raw:String,words:Words):List<String> {
        if(raw.length !in 4..15 || words.known(raw) || raw.toSet().size<3) return emptyList()
        val candidates=mutableSetOf<String>()
        fun offer(w:String) {
            if(words.frequencyCost(w)!=null && w !in blocked) candidates.add(w)
        }
        for(i in raw.indices) {
            for(c in words.neighbors(raw[i])) offer(raw.replaceRange(i,i+1,c.toString()))
            if(i>0) offer(raw.replaceRange(i-1,i+1,"${raw[i]}${raw[i-1]}"))
            if(i>0 && raw[i-1]==raw[i]) offer(raw.removeRange(i,i+1))
            if(i>0 && raw.length>=4) for(c in 'a'..'z') {
                val stem=raw.take(i)+c
                if(words.prefix(stem)) offer(stem+raw.drop(i))
            }
        }
        if(words.prefix(raw)) for(c in 'a'..'z') offer(raw+c)
        return candidates.sortedBy { words.frequencyCost(it) }.take(8)
    }

    // Boundary spelling may change the display after the context pass.
    // Keep uncertainty only for an alternative already supported by the burst.
    fun rebind(before:String,after:String) {
        if(before==after || pending.isEmpty()) return
        val i=token.findAll(before).count()-1
        val choice=pending[i] ?: return
        val word=after.substringAfterLast(' ')
        if(choice.stem!=null && word in choice.candidates && !protected(word) &&
            before.substringBeforeLast(' ',"")==after.substringBeforeLast(' ',""))
            pending[i]=choice.copy(raw=word)
    }

    // Index by word, not character offset. All proposed edits preserve token count.
    fun evaluate(text:String,words:Words,atBoundary:Boolean,protectedLength:Int,observed:String?=null):String {
        if(!Composition.supported(text)) { reset(); return text }
        if(!atBoundary && pending.isEmpty() && verified==null) return text
        val spans=token.findAll(text).toList()
        if(spans.isEmpty()) return text
        val start=Composition.start(text)
        val last=spans.lastIndex
        val history=spans.map { it.value }
        val current=history.last()
        val suffix=spans.last().range.last==text.lastIndex
        if(atBoundary && suffix && spans.last().range.first>=protectedLength) {
            // A provisional spelling may itself be a real word. Only reopen
            // it if the original burst supports it as one of the alternatives.
            val stem=observed?.let { BurstVariants.compact(it,words) }
            val burst=if(stem!=null && !protected(current)) alternatives(stem,words) else emptyList()
            val single=if(burst.isNotEmpty() && (!words.known(current) || current in burst))
                (burst+alternatives(current,words)).distinct().take(10)
            else alternatives(current,words)
            val variants=if(verifier!=null && single.isEmpty() && !words.known(current) &&
                !words.prefix(current) && !protected(current) && current.length in 5..15 &&
                observed==current && current.toSet().size>=4)
                fallback.candidates(current,words).filter { (w,cost) ->
                    w.length>=4 && w.length<=current.length && cost<2.3
                }.keys.take(3)
            else single
            val evidence=stem?.takeIf { !protected(current) && !words.known(it) &&
                (!words.known(current) || current in burst) } ?: current.takeIf {
                it.length in 5..15 && it.toSet().size>=4 && !words.known(it) &&
                    !words.prefix(it) && it.zipWithNext().none { (a,b) -> a==b }
            }
            if(variants.isNotEmpty() || evidence!=null) {
                pending[last]=Choice(current,variants,evidence)
                if(pending.size>12) pending.remove(pending.keys.first())
            }
        }
        val scored=verified
        // Allow a pending check to finish while the next word is being typed.
        // Only an unchanged prefix can receive that evidence. A new boundary
        // or a changed spelling invalidates it, even when the cursor is unchanged.
        if(atBoundary || !text.startsWith(expected+" ")) generation++
        verified=null
        val changes=mutableMapOf<Int,String>()
        if(scored!=null && text.startsWith(scored.first+" ") && expected==scored.first) {
            val newWords=token.findAll(scored.second).map { it.value }.toList()
            for(i in newWords.indices) {
                if(i>=last || newWords[i]==history[i] || spans[i].range.first<maxOf(start,protectedLength))continue
                // A fluent completion of an earlier short prefix can be a different
                // word entirely. Keep competing readings until a cue distinguishes
                // them. The current open word cannot count as independent evidence.
                val slot=pending[i]
                if(i<newWords.lastIndex && slot!=null && slot.raw.length<=4 &&
                    words.prefix(slot.raw) && slot.candidates.size>1){
                    val evidence=history.indices.filter{it!=i && it<last && spans[it].range.first>=start}
                        .map{history[it]}.filter{it.length>=4}
                    val counts=ContextCounts.model
                    fun support(w:String)=if(counts==null)0 else evidence.maxOfOrNull{
                        counts.related(counts.id(it),counts.id(w))
                    } ?: 0
                    val best=support(newWords[i])
                    val rival=slot.candidates.filter{it!=newWords[i]}.maxOfOrNull(::support) ?: 0
                    if(best<4 || best<=rival*2)continue
                }
                changes[i]=newWords[i]
            }
        }
        pending.keys.removeAll { i -> i>last || spans[i].range.first<maxOf(start,protectedLength) ||
            pending[i]?.raw!=history[i] }
        val active=spans.indices.filter { spans[it].range.first>=start }
        if(active.isEmpty())return text
        if(pending.isEmpty() && changes.isEmpty()) return text
        val context=active.map { history[it] }.toSet()
        val guarded=phrases().flatMap{it.split(' ')}.toSet()
        changes.keys.removeAll{history[it] in guarded}
        val personal=phrases().flatMap { it.split(' ').zipWithNext() }.toSet()
        // A new word can resolve any uncertain earlier span, on either side of a period.
        for((i,choice) in pending) {
            if(choice.raw in guarded)continue
            val predicted=Language.expected(history.subList(active.first(),i))
            val previous=history.getOrNull(i-1)?.takeIf { i>active.first() }
            val next=history.getOrNull(i+1)
            val extra=if(choice.stem==null) emptyList() else {
                // Search from context back to the taps. A compound error can
                // miss every entry in the single-edit dictionary shortlist.
                val pool=mutableSetOf<String>()
                for(cue in context) {
                    if(cue==choice.raw) continue
                    pool+=cue
                    pool+=topics[cue].orEmpty()
                }
                pool+=predicted
                fun include(pairs:Set<Pair<String,String>>) {
                    for((a,b) in pairs) {
                        if(a==previous) pool+=b
                        if(b==next) pool+=a
                    }
                }
                include(personal)
                include(commonPairs)
                pool.filter { w -> !protected(w) && words.frequencyCost(w)!=null &&
                    BurstVariants.fits(choice.stem,w,words) }
            }
            val ranked=(choice.candidates+extra).distinct().map { w ->
                val pair=if((previous to w) in commonPairs || (w to next) in commonPairs) 3 else 0
                val saved=if((previous to w) in personal || (w to next) in personal) 4 else 0
                val related=topics[w]?.count { it in context } ?: 0
                val repeated=if(active.any { it!=i && history[it]==w }) 2 else 0
                val prediction=if(w in predicted) 2 else 0
                w to (saved+pair+related*2+repeated+prediction)
            }.sortedByDescending { it.second }
            val winner=ranked.firstOrNull() ?: continue
            if(winner.first!=choice.raw && winner.second>=2 && winner.second>(ranked.getOrNull(1)?.second ?: 0))
                changes[i]=winner.first
        }
        fun apply(edits:Map<Int,String>):String {
            val result=StringBuilder(text)
            for(i in edits.keys.sortedDescending()) {
                val span=spans[i].range
                result.replace(span.first,span.last+1,edits.getValue(i))
            }
            return result.toString()
        }
        if(changes.isNotEmpty()) {
            val revised=apply(changes)
            if(Composition.supported(revised)) {
                changes.keys.forEach { pending.remove(it) }
                return revised
            }
        }
        if(atBoundary && verifier!=null && active.size>=3 && pending.isNotEmpty() && text.length-start<=240) {
            val options=mutableListOf(text)
            // Keep a literal competitor and cover multiple uncertain words before
            // spending the remaining budget on a second choice at a single slot.
            val saved=phrases().flatMap { it.split(' ') }.toSet()
            val eligible=pending.entries.toList().asReversed().mapNotNull { (i,choice) ->
                if(words.known(choice.raw) || protected(choice.raw) || choice.raw in saved) return@mapNotNull null
                val candidates=choice.candidates.filter { !protected(it) && it !in saved && it!=choice.raw }
                if(candidates.isEmpty()) null else i to candidates
            }.take(3)
            for((i,candidates) in eligible) options+=apply(mapOf(i to candidates.first()))
            if(eligible.size>=2) {
                options+=apply(eligible.take(2).associate { it.first to it.second.first() })
            }
            for(k in 1..2) for((i,candidates) in eligible) {
                if(options.size<5 && k<candidates.size) options+=apply(mapOf(i to candidates[k]))
            }
            if(options.size==1) return text
            val ticket=generation
            expected=text
            val prefix=text.take(start)
            val choices=options.map { it.drop(start) }
            verifier.check(choices) { chosen ->
                if(generation==ticket && chosen!=null && chosen in choices.drop(1))
                    verified=text to (prefix+chosen)
            }
        }
        return text
    }

    companion object {
        private val commonPairs=PhraseRescue.pairs.map { it.first() to it.last() }.toSet()
        // Require a unique contextual match before repairing two adjacent-key errors.
        fun doubleSlip(raw:String,words:Words,history:List<String>):String? {
            if(raw.length !in 5..16 || words.known(raw) || words.prefix(raw) || history.isEmpty()) return null
            val options=Language.expected(history)+topics.filterValues { group -> history.any { it in group } }.keys+
                PhraseRescue.pairs.filter { it.first()==history.last() }.map { it.last() }
            return options.singleOrNull { w ->
                w.length==raw.length && w !in blocked && words.known(w) &&
                    raw.indices.count { raw[it]!=w[it] }==2 &&
                    raw.indices.all { raw[it]==w[it] || w[it] in words.neighbors(raw[it]) }
            }
        }
        fun protected(word:String)=word in blocked || Language.protect(word)
        private val blocked=setOf("never","none","dont","cannot","will","wont","cant","must","not")
        // Sparse word associations complement the optional on-device sentence scorer.
        private val topics=listOf(
            "world geography atlas map countries planet earth global globe continents travel international",
            "work office project shift hours job deadline boss company overtime task meeting",
            "word spelling dictionary vocabulary letter phrase language grammar meaning",
            "home house family arrive reached door apartment kitchen bedroom",
            "time clock hour minute watch schedule late early",
            "book read pages author library novel story chapter",
            "coffee tea drink cafe breakfast milk cup",
            "school classroom exam student teacher lesson homework",
            "train station railway ticket platform passengers",
            "flight airport airline plane travel terminal luggage",
            "phone call number text message contact mobile",
            "doctor clinic appointment hospital medicine nurse",
            "money bank payment cash price wallet cost",
            "food eat dinner restaurant lunch meal kitchen",
            "friend friends meet join together tomorrow",
            "water thirsty drink glass bottle river ocean",
            "music songs listen concert band sound",
            "movie cinema film watch theatre tickets",
            "game playing team score match win sports",
            "email inbox send reply attachment address"
        ).map { it.split(' ') }.flatMap { group -> group.map { it to group } }
            .groupBy({it.first},{it.second}).mapValues { (key,groups) -> groups.flatten().toSet()-key }
    }
}
