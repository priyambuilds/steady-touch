package dev.steadytouch

import kotlin.math.*

/** Session only. Each position retains its literal contacts and alternatives
 * produced before the next boundary. A new edit never becomes evidence. */
class SentenceTrack(profile:Profile?=null) {
    data class Span(val taps:String,val visible:String,val alternatives:List<String>,val deliberate:Set<Char> = emptySet(),val landings:List<Map<Char,Double>> = emptyList(), val original:String=taps)
    data class Snapshot(val text:String,val spans:List<Span>,val prefix:String,val suffix:String)
    private val spatial=Landings(profile)
    private val positions=mutableListOf<Map<Char,Double>>()
    private val completed=ArrayDeque<Span>()
    private var current=""
    private var visible=""
    private val alternatives=linkedSetOf<String>()
    private val deliberate=mutableSetOf<Char>()
    private var previousTap:Tap?=null
    private var safe=true
    fun reset() {
        spatial.clear()
        completed.clear(); current=""; visible=""; alternatives.clear(); deliberate.clear();positions.clear(); previousTap=null; safe=true
    }
    fun push(key:Char,tap:Tap?,risk:Double,text:String,paths:List<String> = emptyList()) {
        if(!safe) {
            if(key in " .?!\n") reset()
            return
        }
        if(!Composition.supported(text) || tap?.overlap==true || risk>=.35) {
            reset(); safe=false; return
        }
        if(key in " .?!\n") {
            if(current.isNotEmpty()) {
                val shown=text.trimEnd(' ','.','?','!','\n').substringAfterLast(' ').substringAfterLast('\n')
                if(visible!=shown && visible.isNotEmpty()) alternatives.add(visible)
                completed.addLast(Span(current,shown,alternatives.takeLastValues(),deliberate.toSet(),positions.toList()))
                while(completed.size>96) completed.removeFirst()
            }
            current="";visible="";alternatives.clear();deliberate.clear();positions.clear();previousTap=null
        } else if(key in 'a'..'z' && tap!=null) {
            // A deliberate double constrains its own spelling. Preserve other words.
            if(tap.key==previousTap?.key && tap.down-(previousTap?.up ?: 0)>350)deliberate+=tap.key
            positions+=spatial.estimate(tap)
            current+=key
            val shown=text.substringAfterLast(' ').substringAfterLast('\n')
            if(visible.isNotEmpty() && shown!=visible+key) alternatives.add(visible+key)
            if(shown!=current) alternatives.add(current)
            for(w in paths.take(4)) if(w.length>=3 && w!=shown) alternatives.add(w)
            visible=shown
            previousTap=tap
            if(current.length>40) { reset();safe=false }
        } else { reset();safe=false }
    }
    private fun Set<String>.takeLastValues()=toList().takeLast(6)
    // Reconcile an accepted rewrite without assigning a previous word's taps to
    // a new word. A position-preserving edit can also retain interior matches.
    fun revised(old:Snapshot,text:String,aligned:Boolean=false) {
        reset()
        if(!Composition.supported(text) || !text.startsWith(old.prefix))return
        val next=Regex("[a-z]+").findAll(text.drop(old.prefix.length)).map{it.value}.toList()
        val before=old.spans
        val left=before.zip(next).takeWhile{it.first.visible==it.second}.size
        val right=before.asReversed().zip(next.asReversed()).takeWhile{it.first.visible==it.second}
            .size.coerceAtMost(minOf(before.size,next.size)-left)
        for(i in next.indices){
            val span=when{
                i<left -> before[i]
                aligned && next.size==before.size && next[i]==before[i].visible -> before[i]
                i>=next.size-right -> before[i+before.size-next.size]
                aligned && next.size==before.size -> Span(next[i],next[i],emptyList(),before[i].deliberate,original=before[i].original)
                else -> Span(next[i],next[i],emptyList(),original="")
            }
            if(i==next.lastIndex && text.last() in 'a'..'z'){
                current=span.taps;visible=span.visible
                positions.addAll(span.landings.ifEmpty { List(current.length){emptyMap()} })
                alternatives.addAll(span.alternatives);deliberate.addAll(span.deliberate)
            }else{
                completed.addLast(span)
                if(completed.size>96)completed.removeFirst()
            }
        }
    }

    // Inspect counts only on the touch path. Do the search on the worker.
    fun needsReview()=completed.size>=4 && completed.asReversed().take(8).count {
        it.taps!=it.visible || it.taps.zipWithNext().any { (a,b)->a==b }
    }>=3

    fun freeze(text:String):Snapshot? {
        if(!safe || !Composition.supported(text)) return null
        val all=completed.toMutableList()
        if(current.isNotEmpty()) all+=Span(current,visible,alternatives.takeLastValues(),deliberate.toSet(),positions.toList())
        val ranges=Regex("[a-z]+").findAll(text).toList()
        if(all.isEmpty() || ranges.size<all.size) return null
        val offset=ranges.size-all.size
        var start=offset
        val active=Composition.start(text)
        while(start<ranges.size && ranges[start].range.first<active) start++

        if(start>=ranges.size) return null
        val prefix=text.take(ranges[start].range.first)
        val suffix=text.drop(ranges.last().range.last+1)
        val slice=(start..ranges.lastIndex).map { i ->
            val prior=all[i-offset]
            val w=ranges[i].value
            if(prior.visible==w) prior else prior.copy(visible=w,alternatives=prior.alternatives+prior.visible)
        }

        return Snapshot(text,slice,prefix,suffix)
    }
}

data class PauseRepair(val text:String,val kinds:Set<RepairKind>,val changed:Int,val paths:Int)

/** Worker-only beam. Score combinations, keep the unchanged path, then
 * require each replacement to beat the best competing path for that span. */
class JointSentence(private val words:Words,private val learning:Learning=Learning(),
                    private val saved:Set<String> = emptySet(), private val flow:Boolean=true) {
    private val model=ContextCounts.model
    private val letters="_ abcdefghijklmnopqrstuvwxyz"
    private val short="a i am an as at be by do go he hi if in is it me my no of on or so to up us we ok oh".split(' ').toSet()
    private val pairs=PhraseRescue.pairs.map { it.first() to it.last() }.toSet()
    private val helper=SentenceRepair()
    private val drift=DriftCandidates(words)
    private fun known(s:String)=s in short || words.known(s) || s in saved
    private fun protected(s:String)=s in saved || SentenceContext.protected(s) || s=="no"
    private fun prefix(s:String)=words.prefix(s) || s in short || s.length==1
    private fun collapse(s:String)=buildString { for(c in s) if(c!=lastOrNull()) append(c) }
    private data class Option(val value:String,val cost:Double,val kind:RepairKind?=null,val width:Int=1)
    private data class Path(val parts:List<Option>,val score:Double,val tail:List<String>)
    private fun kind(raw:String,w:String)=when {
        ' ' in w || ' ' in raw -> RepairKind.SPACING
        w.length>raw.length -> RepairKind.OMITTED
        raw.length>w.length -> RepairKind.GROUP
        else -> RepairKind.NEIGHBOR
    }

    // Decode two aligned emissions per tap. A blank can consume a bounce.
    // Only near substitutions, local omissions and supported word splits survive.
    private fun neural(raw:String,frames:Array<FloatArray>,start:Int,physical:List<Map<Char,Double>>?=null):Map<String,Double> {
        if(raw.length !in 3..32) return emptyMap()
        var beam=mapOf("" to 0.0)
        for((i,c) in raw.withIndex()) {
            val x=frames[start+i]
            val top=(0..27).maxOf { x[it] }
            val legal=words.neighbors(c)+c
            val mixed=physical!=null
            val chars=legal.filter { it==c || x[letters.indexOf(it)]>=top-(if(mixed) 7.0 else 4.5) }
            val extra=(1..27).maxBy { x[28+it] }
            val next=mutableMapOf<String,Double>()
            fun offer(w:String,score:Double) {
                if(score>15 || score>=(next[w] ?: 100.0)) return
                if(w.isNotEmpty() && !w.endsWith(' ') && !prefix(w.substringAfterLast(' ').substringAfterLast('\n'))) return
                next[w]=score
            }
            for((p,score) in beam) {
                val last=p.lastOrNull()
                val local=c==last || c==raw.getOrNull(i+1) || last in legal || raw.getOrNull(i+1) in legal
                if(local || mixed && x[0]>=top-1.0) offer(p,score+.18+min(4f,top-x[0])*.46)
                for(k in chars) {
                    val w=p+k
                    val support=physical?.getOrNull(i)?.get(k) ?: 0.0
                    val price=score+min(6f,top-x[letters.indexOf(k)])*.48+
                        if(k==c) 0.0 else if(mixed) .36-.34*support else .56
                    offer(w,price)
                    if(i<raw.lastIndex && extra>1 && x[28+extra]>x[28]-(if(mixed) 1.6 else .6)) {
                        offer(w+letters[extra],price+1.1)
                    }
                    if(i>=1 && raw.length-i>=3 && ' ' !in p && known(w) && !protected(w))
                        offer("$w ",price+if(x[29]>=x[28]) .6 else 1.8)
                }
            }
            if(next.isEmpty()) return emptyMap()
            beam=next.entries.sortedBy { it.value }.take(32).associate { it.toPair() }
        }
        return beam.filter { (s,_) -> s.split(' ').all { known(it) && !protected(it) } }
    }

    // Try a lost separator after each run. Keep only frequent, physically
    // reachable parts. Ending a run must never erase a deliberate double.
    private fun segment(raw:String,offer:(String,Double)->Unit) {
        if(raw.length !in 7..32) return
        val cache=mutableMapOf<String,List<Pair<String,Double>>>()
        fun piece(s:String)=cache.getOrPut(s) {
            if(s.length<2 || s.length>20) return@getOrPut emptyList()
            val candidates=mutableMapOf<String,Double>()
            fun emit(w:String,price:Double) {
                if(w.length<2 || protected(w)) return
                val freq=words.frequencyCost(w) ?: if(w in short) 320 else return
                if(freq<=445 || w.length>=5 && freq<=475) candidates[w]=minOf(price+(freq-340)*.003,candidates[w] ?: 9.0)
            }
            var prefixes=mapOf("" to 0.0)
            for((i,c) in s.withIndex()) {
                val next=mutableMapOf<String,Double>()
                fun add(w:String,cost:Double) {
                    if(cost<=1.26 && cost<(next[w] ?: 2.0)) next[w]=cost
                }
                for((w,cost) in prefixes) {
                    if(prefix(w+c)) add(w+c,cost)
                    if(w.lastOrNull()==c) add(w,cost+.06)
                    else if(w.lastOrNull() in words.neighbors(c) || s.getOrNull(i+1) in words.neighbors(c))
                        add(w,cost+.48)
                }
                prefixes=next.entries.sortedBy { it.value }.take(16).associate { it.toPair() }
            }
            for((w,cost) in prefixes) if(w.length*2>=s.length && (w.length>=3 || collapse(s)==w)) emit(w,cost)
            candidates.entries.sortedBy { it.value }.take(3).map { it.toPair() }
        }
        if(raw.length>=13) {
            // Require a well-supported short middle word and two independent
            // lexical matches before restoring two lost spaces in one span.
            for(i in 4..raw.length-5) {
                val left=piece(raw.take(i)).filter { it.first.length>=4 && it.second<=1.55 }
                if(left.isEmpty() || known(collapse(raw.drop(i)))) continue
                for(j in i+2..minOf(i+6,raw.length-3)) {
                    val center=collapse(raw.substring(i,j))
                    if(center !in short || center.length<2 || protected(center)) continue
                    val right=piece(raw.drop(j)).filter { it.first.length>=3 && it.second<=1.35 }
                    for((a,x) in left) for((b,y) in right) {
                        if(model==null || model.pair(model.id(center),model.id(b))<4) continue
                        offer("$a $center $b",.35+.65*(x+y))
                    }
                }
            }
        }
        for(i in 2..raw.length-2) {
            val left=piece(raw.take(i))
            if(left.isEmpty()) continue
            for((b,y) in piece(raw.drop(i))) for((a,x) in left) {
                if(a==b || a.length+b.length<6) continue
                if(maxOf(x,y)<=.6 || raw.length>=10 && x+y<=1.65)
                    offer("$a $b",.32+x+y)
            }
        }
    }

    private fun options(span:SentenceTrack.Span,frames:Array<FloatArray>,start:Int,last:Boolean,noisy:Boolean,dense:Boolean,severe:Boolean,guess:String?):List<Option> {
        val raw=span.taps
        val shown=span.visible
        val keep=Option(shown,0.0)
        if(dense && !last && raw==shown && raw.length==2 && !known(raw) && !protected(raw) &&
            raw[0]!=raw[1] && (model?.count(raw) ?: 0)==0 &&
            ('a'..'z').none { (words.frequencyCost(raw+it) ?: 999)<350 }) {
            // Require a sentence score gain in addition to one physical miss.
            return listOf(keep)+short.filter { w -> w.length==2 && !protected(w) &&
                w.indices.count { w[it]!=raw[it] }==1 &&
                w.indices.all { w[it]==raw[it] || w[it] in words.neighbors(raw[it]) }
            }.map { Option(it,.37+learning.context[RepairKind.NEIGHBOR.ordinal]*.23,RepairKind.NEIGHBOR) }
        }
        val provisional=known(shown) && raw!=shown && !known(raw) && raw.length>=4 &&
            shown.length>=3 && noisy && !last
        if(protected(shown) || protected(raw) || (known(shown) && !provisional) || raw.length !in 3..32 ||
            raw.toSet().size<2 || raw.windowed(5).any { it.toSet().size==1 }) return listOf(keep)
        val partial=words.prefix(shown)
        if(partial && raw==shown && !noisy && (last || shown.length>=4)) return listOf(keep)
        val paths=neural(raw,frames,start,if(severe)span.landings else null)
        val offers=mutableMapOf<String,Double>()
        fun add(w:String,cost:Double) {
            if(span.deliberate.any { c -> "$c$c" in shown && "$c$c" !in w }) return
            if(w==shown || w.isBlank() || cost>4.2 || w.length*2+2<raw.length) return
            // Do not contract a long spelling to a short function word
            // unless the excess contacts are explainable by repeats.
            if(w.length<=3 && collapse(shown).length>=w.length+2 && collapse(raw).length>w.length)return
            if(severe && w.length>=4 && w.toSet().count { it in raw }<2)return
            if(severe && raw.length<=4 && w.length>=3 && editDistance(w,raw)>=2 &&
                w.toSet().count { it in raw }<2)return
            if(provisional && (' ' in w || w.length<3 || w.length>raw.length ||
                    (words.frequencyCost(w) ?: 999)>420)) return
            val parts=w.split(' ')
            if(parts.any { !known(it) || protected(it) }) return
            if(last && partial && w.startsWith(shown) && w!=raw) return
            if(parts.size>1 && raw.length<8 && parts.none { it.length>=4 }) return
            if(parts.size>1 && (!noisy && parts.any { it.length<3 } || parts.any { it.length<2 })) return
            if(cost<(offers[w] ?: 100.0)) offers[w]=cost
        }
        if(known(raw)) add(raw,.15)
        val min=paths.values.minOrNull() ?: 0.0
        for((w,cost) in paths) {
            val count=editDistance(collapse(w.replace(" ","")),collapse(raw))
            if(count>maxOf(1,raw.length/(if(severe)2 else 3)) || (' ' in w && count>0 && raw.length<10 && (!severe || count>1))) continue
            val split=' ' in w
            val highNoise=severe && !partial && !provisional && raw.length>=5 && cost<raw.length*1.18
            if(highNoise && (!split || w.split(' ').all { (words.frequencyCost(it) ?: if(it in short)310 else 999)<=445 }))
                add(w,(cost-min)*.72+count*.24+if(split) .65 else .24)
            else add(w,(cost-min)*.47+count*(if(severe) .36 else .6)+if(split) 1.05 else .42)
        }
        if(noisy && !provisional) {
            if(dense && !known(raw) && !partial)drift.search(raw,span.landings,severe,::add)
            segment(raw,::add)
            if(raw!=shown) segment(shown,::add)
        }
        if(!provisional) for((w,price) in helper.candidates(shown,words)) add(w,price*.64)
        if(raw!=shown) for((w,price) in helper.candidates(raw,words)) add(w,price*.74)
        if(guess!=null && !partial && !provisional && !known(raw) && !known(shown) &&
            guess.length>=3 && known(guess) && !protected(guess) && editDistance(raw,guess)<=2 &&
            span.deliberate.isEmpty()) add(guess,.78)
        for(s in span.alternatives) {
            if(s.length>=shown.length-1 && editDistance(s,shown)<=2 && known(s) &&
                s.length>=3 && (s==raw || s in paths)) add(s,.85)
        }
        for(s in listOf(shown,raw,collapse(raw)).distinct()) if(s.length in 6..26) {
            for(i in 2..s.length-2) {
                val a=s.take(i); val b=s.drop(i)
                if(known(a) && known(b) && a!=b) add("$a $b",if(s==shown) .9 else 1.15)
            }
        }
        val unknown=if(provisional) -.42 else if(partial) .2 else if(noisy) 1.42 else .64
        return listOf(keep)+offers.map { (w,cost) ->
            val k=kind(shown,w)
            val frequency=w.split(' ').map { words.frequencyCost(it) ?: 310 }.average()
            val first=w.substringBefore(' ')
            val doubleLoss=if(' ' in w && first.indices.any { j ->
                val other=first.take(j)+first[j]+first.drop(j)
                known(other) && raw.startsWith(first.take(j)+first[j]+first[j]) &&
                    "${first[j]}${first[j]}" !in first
            }) .85 else 0.0
            val penalty=cost+doubleLoss+(frequency-365)*.006+learning.context[k.ordinal]*.23-unknown-
                (if(w in paths) .48 else 0.0)
            Option(w,penalty,k)
        }.sortedBy { it.cost }.take(7)
    }

    private fun language(tail:List<String>,w:String):Double {
        val counts=model ?: return 0.0
        val b=tail.lastOrNull() ?: return 0.0
        val a=tail.getOrNull(tail.lastIndex-1)
        val id=counts.id(w)
        val left=counts.id(b)
        val pair=counts.pair(left,id)
        val triple=if(a==null) 0 else counts.triple(counts.id(a),left,id)
        val related=tail.takeLast(12).maxOf { counts.related(counts.id(it),id) }
        return .22*ln(1.0+pair).coerceAtMost(4.0)+.32*ln(1.0+triple).coerceAtMost(4.0)+
            .24*ln(1.0+related).coerceAtMost(3.0)+(if((b to w) in pairs) .52 else 0.0)
    }

    fun repair(snapshot:SentenceTrack.Snapshot):PauseRepair? {
        val spans=snapshot.spans
        if(spans.size<2 || spans.size>97 || !Composition.supported(snapshot.text)) return null
        val ranges=Regex("[a-z]+").findAll(snapshot.text).toList().takeLast(spans.size)
        if(ranges.map { it.value }!=spans.map { it.visible }) return null
        val damaged=spans.count { it.taps!=it.visible || !known(it.visible) }
        val unfinished=snapshot.suffix.isEmpty() && spans.last().let { it.taps==it.visible && !known(it.visible) && words.prefix(it.visible) }
        val noisy=damaged>=(if(unfinished) 3 else 2)
        val dense=damaged>=4 && damaged*2>=spans.size &&
            spans.count { it.taps!=it.visible || it.taps.zipWithNext().any { (a,b)->a==b } }>=2
        val severe=dense && spans.size>=6 && spans.count { !known(it.visible) }>=maxOf(4,spans.size/3)
        // A late sentence may drift even after earlier sentences were repaired.
        val localBurst=BooleanArray(spans.size)
        val fixed=StringBuilder(snapshot.text)
        var replaced=0
        // Independently recover coherent displacement across line breaks. Use only
        // original contacts, never an autocorrection as an anchor or a split word.
        val global=if(flow && spans.size>=8 && spans.all{it.original.isNotEmpty()} &&
            spans.count{!known(it.original)}*4>=spans.size*3)
            DirectionalRepair.decode(spans.map{it.original},words,short) else null
        var end=spans.size
        while(end>0){
            var begin=end-1
            while(begin>0 && snapshot.text[ranges[begin-1].range.last+1]==' ')begin--
            val line=spans.subList(begin,end)
            if(line.size>=4 && line.count { !known(it.taps) }*5>=line.size*4 &&
                line.count { !known(it.visible) }*5>=line.size*3){
                for(i in begin until end)localBurst[i]=true
            }
            if(line.all{it.original.isNotEmpty()} && line.count { !known(it.original) }*3>=line.size*2){
                val recovered=DirectionalRepair.decode(line.map { it.original },words,short) ?: global?.subList(begin,end)
                if(recovered!=null)for(j in line.indices.reversed()){
                    val w=recovered[j] ?: continue
                    val span=line[j]
                    val i=begin+j
                    if(w==span.visible || protected(w) || protected(span.visible) || protected(span.taps) ||
                        known(span.original) || protected(span.original) || span.deliberate.isNotEmpty() || ranges[i].range.first<Composition.start(snapshot.text) ||
                        (i==spans.lastIndex && snapshot.suffix.isEmpty() && words.prefix(span.visible)))continue
                    fixed.replace(ranges[i].range.first,ranges[i].range.last+1,w)
                    replaced++
                }
            }
            end=begin
        }
        if(replaced>=3 && Composition.supported(fixed.toString()))
            return PauseRepair(fixed.toString(),setOf(RepairKind.NEIGHBOR),replaced,4)
        val extreme=localBurst.any { it } || spans.size>=5 && spans.count { !known(it.taps) }*5>=spans.size*4 &&
            spans.count { !known(it.visible) }*2>=spans.size
        // Respect the trained input limit. Split only between whole words.
        val frames=ArrayList<FloatArray>()
        val chunk=StringBuilder()
        fun flush():Boolean {
            if(chunk.isEmpty())return true
            if(frames.isNotEmpty())frames.add(FloatArray(0)) // skipped separator
            val input=chunk.toString()
            val specialist=if(extreme)SequenceRepair.displaced(input) ?: SequenceRepair.severe(input)
                else if(severe)SequenceRepair.severe(input) else null
            frames.addAll((specialist ?: SequenceRepair.sentence(input))?.asList() ?: return false)
            chunk.clear()
            return true
        }
        for(span in spans){
            if(chunk.length+1+span.taps.length>192 && !flush())return null
            if(chunk.isNotEmpty())chunk.append(' ')
            chunk.append(span.taps)
        }
        if(!flush())return null
        val evidence=frames.toTypedArray()
        val guesses=if(flow && noisy){
            val input=spans.joinToString(" "){it.taps}
            FlowModel.decode(input)?.split(' ')?.takeIf{it.size==spans.size && it.none(String::isEmpty)}
        }else null
        val globalBurst=extreme && spans.count { !known(it.visible) }*4>=spans.size*3
        val burst=if(extreme)
            BurstDirection(words,short) else null
        // Context from either side of the word, across single line breaks.
        // Only untouched dictionary anchors can support a paragraph edit.
        val anchors=if(severe) spans.filter { it.visible==it.taps && it.visible.length>=4 &&
            known(it.visible) && !protected(it.visible) }.map { it.visible }.distinct() else emptyList()
        fun support(w:String):Double {
            val counts=model ?: return 0.0
            if(w.length<3 || anchors.isEmpty())return 0.0
            if(w in anchors)return .9
            val id=counts.id(w)
            val best=anchors.maxOf { counts.related(id,counts.id(it)) }
            return .24*ln(1.0+best).coerceAtMost(3.0)
        }
        val paths=Array(spans.size+1) { mutableListOf<Path>() }
        paths[0].add(Path(emptyList(),0.0,emptyList()))
        var start=0
        for((i,span) in spans.withIndex()) {
            val opts=options(span,evidence,start,i==spans.lastIndex && snapshot.suffix.isEmpty(),noisy,dense || extreme,severe || extreme,guesses?.get(i)).toMutableList()
            if(burst!=null && (globalBurst || localBurst[i]) && !known(span.visible) && !known(span.taps) && !protected(span.taps) &&
                !protected(span.visible) && span.deliberate.isEmpty() && !words.prefix(span.visible)){
                val ranked=burst.alternatives(span.taps,evidence,start)
                val best=ranked.firstOrNull()
                if(best!=null && !protected(best.first) && best.second<.74*span.taps.length &&
                    (ranked.getOrNull(1)?.second ?: 99.0)-best.second>1.45){
                    opts+=Option(best.first,-.79+learning.context[RepairKind.NEIGHBOR.ordinal]*.23,RepairKind.NEIGHBOR)
                }
            }
            start+=span.taps.length+1
            val right=spans.getOrNull(i+1)
            if(right!=null && span.deliberate.isEmpty() && right.deliberate.isEmpty() && ranges[i+1].range.first-ranges[i].range.last==2 &&
                snapshot.text[ranges[i].range.last+1]==' ' &&
                !protected(span.visible) && !protected(right.visible) && !known(span.visible) &&
                !known(right.visible) && !known(span.taps) && !known(right.taps)) {
                val joined=span.visible+right.visible
                if(joined.length>=5 && !protected(joined) && (words.frequencyCost(joined) ?: 999)<=440)
                    opts+=Option(joined,-.92+.23*learning.context[RepairKind.SPACING.ordinal],RepairKind.SPACING,2)
            }
            val sorted=paths[i].sortedBy { it.score }
            val beam=(sorted.take(12)+sorted.filter { p -> p.parts.all { it.kind==null } }.take(1)).distinct()
            for(path in beam) for(option in opts) {
                var cost=path.score+option.cost
                var tail=if(i>0 && snapshot.text[ranges[i-1].range.last+1] in ".?!\n") emptyList() else path.tail
                for(w in option.value.split(' ')) {
                    cost-=language(tail,w)+support(w)
                    tail=(tail+w).takeLast(12)
                }
                paths[i+option.width]+=Path(path.parts+option,cost,tail)
            }
        }
        val ranked=paths.last().sortedBy { it.score }
        val best=ranked.firstOrNull() ?: return null
        val out=StringBuilder(snapshot.text)
        val kinds=mutableSetOf<RepairKind>()
        var index=spans.size
        var edits=0
        for(opt in best.parts.asReversed()) {
            index-=opt.width
            val k=opt.kind ?: continue
            val rival=ranked.firstOrNull { p ->
                var pos=0
                p.parts.none { part ->
                    val same=pos==index && opt==part
                    pos+=part.width
                    same
                }
            } ?: continue
            if(rival.score-best.score < (if(k==RepairKind.SPACING) .7 else .54)) continue
            if(ranges[index].range.first<Composition.start(snapshot.text)) continue
            out.replace(ranges[index].range.first,ranges[index+opt.width-1].range.last+1,opt.value)
            edits++;kinds.add(k)
        }
        var result=out.toString()
        // Keep one intentional double space. Collapse multiple internal
        // duplicates only when the joint pass has independent noise evidence.
        if(edits>=2 && noisy && learning.context[RepairKind.SPACING.ordinal]<=0) {
            val tail=result.drop(snapshot.prefix.length)
            val runs=Regex("(?<=[a-z])  (?=[a-z])")
            val n=runs.findAll(tail).count()
            if(n>=2) {
                result=snapshot.prefix+runs.replace(tail," ")
                kinds.add(RepairKind.SPACING)
                edits+=n
            }
        }
        if(edits==0 || result==snapshot.text || !Composition.supported(result)) return null
        return PauseRepair(result,kinds,edits,ranked.size)
    }
}

/** A late worker completion can never edit a subsequent composition. */
class ReviewEpoch {
    private var value=0L
    fun ticket()=value
    fun cancel() { value++ }
    fun valid(ticket:Long)=value==ticket
}
