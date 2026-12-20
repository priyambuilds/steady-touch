package dev.steadytouch

import kotlin.math.ln

/** Keeps only contact-supported contenders for words in the current composition.
 * No alternatives are manufactured for the unfinished word on letter events. */
internal class SentenceWindow(private val saved:()->List<String>) {
    private data class Choice(val word:String,val penalty:Double)
    private data class Slot(val shown:String,val options:List<Choice>,val real:Boolean)
    private val slots=linkedMapOf<Int,Slot>()
    private val chars='a'..'z'
    private val tokens=Regex("[a-z]+")
    private val pairs=PhraseRescue.pairs.map { it.first() to it.last() }.toSet()
    private val short="a i am an as at be by do go he hi if in is it me my no of on or so to up us we ok oh".split(' ').toSet()
    fun reset()=slots.clear()
    private fun generate(raw:String,words:Words,model:ContextCounts):Slot? {
        if(raw.length !in 2..16 || raw.any { it !in chars } || raw in short || SentenceContext.protected(raw) ||
            raw.toSet().size<2 || raw.windowed(3).any { it.toSet().size==1 }) return null
        val real=words.known(raw)
        if(real && (raw.length!=3 || raw.last()!=raw[1] || model.count(raw)>8)) return null
        val costs=mutableMapOf<String,Double>()
        fun add(w:String,cost:Double) {
            if(w==raw || w=="no" || SentenceContext.protected(w) || model.count(w)<4) return
            if(w !in short && (words.frequencyCost(w) ?: 999)>520) return
            if(cost<(costs[w] ?: 10.0)) costs[w]=cost
        }
        if(raw.length==2) {
            if(model.count(raw)>8) return null
            for(i in raw.indices) for(k in words.neighbors(raw[i])) {
                val w=raw.replaceRange(i,i+1,k.toString())
                if(w in short) add(w,1.6)
            }
        } else {
            if(raw.last()==raw[raw.lastIndex-1]) add(raw.dropLast(1),if(real) 2.5 else 1.25)
            for(i in 0..raw.length) {
                val prefix=raw.take(i)
                if(i>0 && !words.prefix(prefix)) break
                for(c in 'a'..'z') if(words.prefix(prefix+c)) {
                    val doubled=raw.getOrNull(i)==c || raw.getOrNull(i-1)==c
                    add(prefix+c+raw.drop(i),when {
                        real -> 2.55
                        doubled -> .92
                        i==raw.length -> if(raw.length>=5) 1.33 else 2.15
                        else -> 1.36
                    })
                }
            }
            if(!real && raw.length>=4 && !words.prefix(raw)) for(i in raw.indices) {
                for(c in words.neighbors(raw[i])) add(raw.replaceRange(i,i+1,c.toString()),1.4)
                if(i>0 && raw[i]==raw[i-1]) add(raw.removeRange(i,i+1),1.12)
            }
        }
        val options=costs.map { Choice(it.key,it.value) }.sortedBy { it.penalty }.take(8)
        return if(options.isEmpty()) null else Slot(raw,options,real)
    }

    fun revise(text:String,observed:String?,words:Words,protected:Int,boundary:Boolean):String {
        if(!Composition.supported(text)) { reset(); return text }
        val model=ContextCounts.model ?: return text
        if(!boundary && slots.isEmpty()) return text
        val spans=tokens.findAll(text).toList()
        val end=spans.lastIndex
        if(end<0) { reset(); return text }
        val start=maxOf(Composition.start(text),protected)
        val vocab=saved().flatMap { it.split(' ') }.toSet()
        slots.keys.removeAll { i -> i>=end || spans[i].range.first<start ||
            slots[i]?.shown!=spans[i].value || spans[i].value in vocab }
        val last=spans.last()
        if(boundary && last.range.last==text.lastIndex && last.range.first>=start &&
            last.value==observed && observed !in vocab) {
            generate(last.value,words,model)?.let { slots[end]=it }
            if(slots.size>16) slots.remove(slots.keys.first())
        }
        if(slots.isEmpty() || end<1) return text
        if(!boundary && !words.known(last.value) && last.value !in short) return text
        val line=spans.map { it.value }.toMutableList()
        val ids=IntArray(line.size) { model.id(line[it]) }
        val join=BooleanArray(line.size) { i -> i>0 && spans[i-1].range.first>=start &&
            spans[i].range.first-spans[i-1].range.last==2 && text[spans[i].range.first-1]==' ' }
        fun score(i:Int,w:String):Double {
            val id=model.id(w)
            if(id==0) return 0.0
            val left=if(join[i]) ids[i-1] else 0
            val right=if(i<end && join[i+1]) ids[i+1] else 0
            val a=model.pair(left,id)
            val b=model.pair(id,right)
            val mid=model.triple(left,id,right)
            val before=if(i>=2 && join[i-1]) model.triple(ids[i-2],left,id) else 0
            val after=if(i+2<=end && join[i+2]) model.triple(id,right,ids[i+2]) else 0
            val pair=left!=0 && (line[i-1] to w) in pairs || right!=0 && (w to line[i+1]) in pairs
            var related=0
            for(j in ids.indices) if(j!=i && spans[j].range.first>=start) {
                related=maxOf(related,model.related(id,ids[j]))
            }
            fun weight(count:Int)=ln(1.0+count).coerceAtMost(3.6)
            return .58*(weight(a)+weight(b))+.68*weight(mid)+.32*(weight(before)+weight(after))+
                .62*weight(related)+(if(pair) 1.45 else 0.0)
        }
        val fixes=mutableMapOf<Int,String>()
        // Right-to-left then left-to-right to let a resolved neighbour supply
        // context. Re-evaluate the margin with the entire proposed line below.
        fun best(i:Int,slot:Slot):String? {
            val base=score(i,slot.shown)
            var winner:String?=null
            var first=0.0
            var second=0.0
            for((w,cost) in slot.options) {
                if(w in vocab) continue
                val risky=slot.real || slot.shown.length==2
                if(risky) {
                    if(i==0 || i>=end || (!boundary && i==end-1) || !join[i] || !join[i+1]) continue
                    val original=model.id(slot.shown)
                    val candidate=model.id(w)
                    val left=ids[i-1]
                    val right=ids[i+1]
                    val support=model.triple(left,candidate,right)
                    if(model.triple(left,original,right)>0) continue
                    if(slot.real) {
                        val phrase=(w to line[i+1]) in pairs && model.pair(left,candidate)>=3 &&
                            model.pair(candidate,right)>=3 && model.count(slot.shown)==0
                        if((support==0 && !phrase) || model.pair(left,original)>0 ||
                            model.pair(original,right)>0) continue
                    } else if(support<3 || model.pair(left,candidate)<5 ||
                        model.pair(candidate,right)<10) continue
                }
                if(slot.shown.length in 3..4 && words.prefix(slot.shown) && w.startsWith(slot.shown)
                    && !slot.real && w.last()!=slot.shown.last()) continue
                val value=score(i,w)-base-cost
                if(value>first) { second=first; first=value; winner=w }
                else if(value>second) second=value
            }
            return winner?.takeIf { first-second>=(if(slot.real || slot.shown.length==2) .8 else .38) }
        }
        for(order in listOf(slots.keys.reversed(),slots.keys.toList())) for(i in order) {
            val slot=slots.getValue(i)
            val result=best(i,slot)
            if(result==null) fixes.remove(i) else fixes[i]=result
            line[i]=result ?: slot.shown
            ids[i]=model.id(line[i])
        }
        if(fixes.isEmpty()) return text
        val output=StringBuilder(text)
        for(i in fixes.keys.sortedDescending()) {
            val span=spans[i].range
            output.replace(span.first,span.last+1,fixes.getValue(i))
        }
        val revised=output.toString()
        if(!Composition.supported(revised)) return text
        slots.keys.removeAll(fixes.keys)
        return revised
    }
}
