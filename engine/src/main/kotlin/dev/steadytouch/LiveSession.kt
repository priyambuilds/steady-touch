package dev.steadytouch

internal data class PhysicalPath(val text:String,val cost:Double)

/** An overlay on the physical stream. Never send a guessed spelling back as a touch. */
internal class LiveSession(verifier:SentenceVerifier?=null,private val phrases:()->List<String> = { emptyList() }) {
    private val context=SentenceContext(verifier,phrases)
    private val sentence=SentenceRepair(phrases)
    private val window=SentenceWindow(phrases)
    private val beam=ContactBeam()
    fun observe(t:Tap,words:Words,risk:Double) = beam.push(t,words,risk)
    fun split() { beam.clear(); priorUp=null; deliberate=false }
    private var evidence:String?=null
    private var priorUp:Long?=null
    private var deliberate=false
    private var visible=""
    private var physical=""
    private var rejected=""
    private val previous=ArrayDeque<Pair<String,String>>()
    private var edits=emptyMap<String,Double>()

    fun reset() { window.reset(); sentence.clear(); evidence=null; context.reset(); beam.clear(); priorUp=null; deliberate=false; previous.clear(); visible=""; physical=""; rejected=""; edits=emptyMap() }
    fun reject(text:String) { reset(); rejected=text.trimEnd() }
    fun source(text:String)=if(text==visible) physical else text

    // Keep rejected words literal through the next two words, even on a later pair match.
    private fun allowed(text:String):Boolean = rejected.isEmpty() || text==rejected || text.startsWith("$rejected ")

    fun boundary(input:String,words:Words,repeats:Boolean,separator:Char=' '):String {
        if(input.endsWith(' ')) {
            evidence=null
            return if(separator==' ' && repeats && sentence.noisy() && input.length>rejected.length &&
                !input.endsWith("  ") && !input.dropLast(1).endsWith('.')) input.dropLast(1) else input
        }
        val observed=evidence.takeIf { repeats && input==visible }
        evidence=null
        if(input.substringAfterLast(' ').substringAfterLast('\n') in phrases().flatMap { it.split(' ') }) return input
        val contextual=context.evaluate(input,words,true,rejected.length,observed)
        val joint=if(observed!=null && Composition.supported(contextual))
            sentence.repair(contextual,observed,words,rejected.length) else contextual
        val initial=when {
            joint!=contextual && allowed(joint) && Composition.supported(joint) -> joint
            contextual!=input && allowed(contextual) -> contextual
            input.endsWith('.') || input.endsWith('?') || input.endsWith('!') -> input
            else -> resolveBoundary(input,words,repeats)
        }
        val fixed=if(repeats && allowed(initial)) window.revise(initial,observed,words,rejected.length,true) else initial
        context.rebind(input,fixed)
        previous.addLast(fixed to source(input).substringAfterLast(' ').substringAfterLast('\n'))
        if(previous.size>2) previous.removeFirst()
        edits=emptyMap()
        return fixed
    }

    private fun resolveBoundary(input:String,words:Words,repeats:Boolean):String {
        if(input==rejected) return input
        // A provisional substitution may hide a repeated letter. At the boundary
        // compare the physical pair before accepting a dictionary-only guess.
        val original=source(input)
        if(original!=input && ' ' in original.substringAfterLast('\n') && original.substringAfterLast(' ', "").all { it in 'a'..'z' }) {
            val left=original.substringBeforeLast(' ').substringAfterLast(' ').substringAfterLast('\n')
            val right=original.substringAfterLast(' ').substringAfterLast('\n')
            val pair=if(left.all { it in 'a'..'z' }) SentenceAssist.pair(left,right,words,repeats) else null
            if(pair!=null) {
                val revised=original.dropLast(left.length+1+right.length)+pair
                if(allowed(revised) && Composition.supported(revised)) return revised
            }
        }
        val tail=input.substringAfterLast(' ').substringAfterLast('\n').trimEnd('.','?','!')
        if(words.prefix(tail) && !words.known(tail) && tail.length>=4) return input
        val local=input.substringAfterLast('\n').substringAfterLast('.').substringAfterLast('?').substringAfterLast('!').trimStart()
            .split(' ').takeLast(2).joinToString(" ")
        val repaired=SentenceAssist.onSpace(local,words,repeats) ?: return input
        val fixed=input.dropLast(local.length)+repaired
        return if(allowed(fixed)) fixed else input
    }

    fun update(input:String,paths:List<PhysicalPath>,words:Words,repeats:Boolean,tap:Tap?=null,emitted:Int=input.substringAfterLast(' ').substringAfterLast('\n').length):String {
        if(!Composition.supported(input)) { reset(); return input }
        if(input.endsWith(' ')) return input
        if(rejected.isNotEmpty() && input!=rejected && !input.startsWith("$rejected ")) rejected=""
        val local=input.substringAfterLast('\n').substringAfterLast('.').substringAfterLast('?').substringAfterLast('!').trimStart()
        if(local.isEmpty()) return input
        val tokens=local.split(' ').toMutableList()
        val end=tokens.lastIndex
        val raw=tokens.last()
        val prior=physical.substringAfterLast(' ').substringAfterLast('\n')
        if(raw.length==1 || input.substringBeforeLast(' ',"")!=physical.substringBeforeLast(' ',""))
            deliberate=false
        else if(tap!=null && prior.lastOrNull()==tap.key && priorUp?.let { tap.down-it>350 }==true)
            deliberate=true
        priorUp=tap?.up
        val costs=mutableMapOf<String,Double>()
        if(input==physical+raw.last() && prior.isNotEmpty() && raw.length==prior.length+1)
            for((prefix,cost) in edits) costs[prefix+raw.last()]=cost
        for(path in paths) {
            if(path.text.isEmpty() || path.cost>2.5 || emitted !in 1..raw.length) continue
            val option=raw.dropLast(emitted)+path.text
            if(option!=raw)
                costs[option]=minOf(costs[option] ?: Double.MAX_VALUE,path.cost)
        }
        edits=costs.entries.sortedBy { it.value }.take(16).associate { it.toPair() }
        var defer=false
        // Include overlapping pairs. A later word can disambiguate an earlier miss.
        for(i in maxOf(1,end-1)..end) {
            val priorWord=previous.firstOrNull { it.first==tokens.take(i).joinToString(" ") }?.second
            val direct=SentenceAssist.pair(tokens[i-1],tokens[i],words,repeats)
            // Only reopen a provisional dictionary correction with fresh supporting evidence.
            val recovered=if(direct==null && priorWord!=null && priorWord!=tokens[i-1] &&
                !words.known(priorWord)) SentenceAssist.pair(priorWord,tokens[i],words,repeats) else null
            val pair=(direct ?: recovered)?.split(' ') ?: continue
            if(i==end && pair[1].length!=raw.length) {
                // An unambiguous phrase and a duplicate agree. A long pause or
                // expressive stretch still keeps the literal spelling.
                if(pair[1].length>raw.length) continue
                if(!repeats || deliberate || raw.windowed(3).any { it.toSet().size==1 }) {
                    defer=true
                    continue
                }
            }
            if(pair[0]!=tokens[i-1] && Language.protect(tokens[i-1])) continue
            tokens[i-1]=pair[0]; tokens[i]=pair[1]
        }
        val contactWord=beam.original()
        evidence=contactWord?.takeIf { repeats && !deliberate }
        if(!defer && tokens[end]==raw) {
            val history=tokens.dropLast(1)
            val aligned=if(repeats) beam.candidate(raw,words,history,edits) else null
            val grouped=if(repeats && !deliberate) ClusterSpelling.repair(raw,words,history,edits) else null
            val quick=if(!words.prefix(raw)) words.immediate(raw,repeats && !deliberate) else null
            val burst=if(grouped==null && aligned==null) evidence?.let { BurstVariants.repair(it,raw,words) } else null
            val ranked=grouped ?: aligned ?: burst ?: quick ?: rank(raw,words,history)
            tokens[end]=if(ranked==raw) SentenceContext.doubleSlip(raw,words,history) ?: raw else ranked
        }
        if(repeats && !deliberate && contactWord!=null && (!words.known(raw) || (words.frequencyCost(raw) ?: 0)>550)) {
            val compact=contactWord.fold("") { a,c -> if(a.lastOrNull()==c) a else a+c }
            if(compact.length==2 && contactWord.length>=3 && end>0 &&
                listOf(tokens[end-1],compact) in PhraseRescue.pairs && raw.length>=compact.length &&
                contactWord.length<=6 && contactWord.all { it in compact }) tokens[end]=compact
        }
        // A motor suppression can remove a distinct letter in an otherwise
        // clean word. Prefer the exact taps when there is just one such gap.
        if(repeats && contactWord!=null && contactWord.length in 4..16 &&
            contactWord.length==raw.length+1 && words.known(contactWord) &&
            contactWord.zipWithNext().none { (a,b) -> a==b } &&
            contactWord.indices.any { contactWord.removeRange(it,it+1)==raw }) {
            tokens[end]=contactWord
        }
        if(tokens[end]==raw && !defer)
            evidence?.let { sentence.live(it,raw,words) }?.let { tokens[end]=it }
        val saved=phrases().flatMap { it.split(' ') }.toSet()
        // A valid double can disappear during grouping. On strong literal
        // evidence prefer the common spelling to a shorter incidental word.
        val proposed=tokens[end]
        if(contactWord!=null && contactWord.length>=5 && contactWord.length>proposed.length &&
            !SentenceContext.protected(proposed) && proposed !in saved &&
            contactWord.zipWithNext().any { it.first==it.second } &&
            (words.frequencyCost(contactWord) ?: 999)<=425 &&
            (words.frequencyCost(proposed) ?: 999)>(words.frequencyCost(contactWord) ?: 999)+30)
            tokens[end]=contactWord
        if(contactWord in saved && contactWord!=null) tokens[end]=contactWord
        if(raw in saved) tokens[end]=raw
        if(saved.isNotEmpty()) local.split(' ').forEachIndexed { i,s -> if(s in saved) tokens[i]=s }
        val localResult=input.dropLast(local.length)+tokens.joinToString(" ")
        val contextual=context.evaluate(localResult,words,false,rejected.length)
        val candidate=if(repeats && allowed(contextual)) window.revise(contextual,null,words,rejected.length,false) else contextual
        val result=if(allowed(candidate) && Composition.supported(candidate)) candidate else input
        visible=result
        // Earlier words are stable. Only the current word may still be a partial prefix.
        physical=if(result==input) input else result.dropLast(tokens.last().length)+raw
        return result
    }

    private fun rank(raw:String,words:Words,history:List<String>):String {
        if(raw.length !in 3..16 || words.known(raw) || raw.toSet().size<3 ||
            raw.windowed(3).any { it.toSet().size==1 }) return raw
        val validPrefix=words.prefix(raw)
        val expected=Language.expected(history)
        var best=raw
        var first=Double.POSITIVE_INFINITY
        var second=first
        // Search one neighbouring substitution in the mutable tail. A partial prefix
        // requires independent support from the personalized physical beam.
        for(i in maxOf(0,raw.length-4)..raw.lastIndex) for(key in words.neighbors(raw[i])) {
            val option=raw.replaceRange(i,i+1,key.toString())
            val frequency=words.frequencyCost(option)
            val cost=edits[option]
            if(frequency==null && (!words.prefix(option) || cost==null || cost>1.0)) continue
            if(validPrefix || raw.length<4) {
                if(cost==null || cost>.65 || i==raw.lastIndex) continue
            }
            val score=(cost?.coerceAtLeast(0.0)?.times(.35) ?: 1.1)+
                (frequency?.times(.002) ?: 1.0) - (if(option in expected) .45 else 0.0)
            if(score<first) { second=first; first=score; best=option }
            else if(score<second) second=score
        }
        return if(first<2.04 && second-first>=.18) best else raw
    }
}
