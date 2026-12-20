package dev.steadytouch

/** Second pass. Later untouched occurrences can disambiguate an earlier uncertain word. */
object ParagraphReview {
    data class Plan(val choice:GrammarChoice,val direct:Boolean)
    fun plan(s:SentenceTrack.Snapshot,v:DraftLedger.View,words:Words,saved:Set<String>):Plan? {
        if(v.text!=s.text || v.spans.size!=s.spans.size || s.spans.size<3)return null
        val ranges=Regex("[a-z]+").findAll(s.text).toList().takeLast(s.spans.size)
        if(ranges.map{it.value}!=s.spans.map{it.visible})return null
        fun blocked(w:String)=w in saved || SentenceContext.protected(w)
        val anchors=s.spans.indices.filter{ i->
            val a=s.spans[i]
            a.original==a.visible && a.taps==a.visible && a.taps.length>=4 && !blocked(a.taps) && words.known(a.taps) &&
                ranges[i].range.last<s.text.lastIndex
        }
        val counts=ContextCounts.model
        for(i in 0 until s.spans.size-2){
            val part=s.spans[i]
            val raw=part.taps
            if(raw!=part.original || raw.length !in 4..18 || words.known(raw) || blocked(raw) || blocked(part.visible) ||
                part.deliberate.isNotEmpty() || v.spans[i].locked || words.prefix(raw))continue
            val later=anchors.filter{it>i+1}.map{s.spans[it].visible}.distinct()
            if(later.isEmpty())continue
            val candidates=(later+v.spans[i].alternatives+SentenceRepair().candidates(raw,words).keys)
                .distinct().filter{it.length>=4 && it!=part.visible && words.known(it) && !blocked(it) &&
                    editDistance(it,raw)==1 && !it.contains(' ')}
            val echoes=candidates.filter{it in later}
            if(echoes.size>1 || part.visible in later)continue
            val best=echoes.singleOrNull() ?: candidates.map { w->
                w to (counts?.let{m->later.maxOf{m.related(m.id(it),m.id(w))}} ?: 0)
            }.sortedByDescending{it.second}.let{list->
                list.firstOrNull()?.takeIf{it.second>=5 && it.second>3*(list.getOrNull(1)?.second ?: 0)}?.first
            } ?: continue
            val r=ranges[i].range
            val result=s.text.replaceRange(r,best)
            if(!Composition.supported(result))continue
            val direct=best in later && raw==part.visible && raw.length>=5 && raw.indices.any{j->
                raw[j]==raw.getOrNull(j+1) && raw.removeRange(j,j+1)==best
            }
            if(!direct && words.known(part.visible) && best !in v.spans[i].alternatives)continue
            val begin=ranges[maxOf(0,i-6)].range.first
            val end=minOf(s.text.length,begin+224)
            if(end<=r.last)return null
            if(!direct && later.none{it in s.text.substring(r.last+1,end)})continue
            return Plan(GrammarChoice(s.text.substring(begin,end),result.substring(begin,end+best.length-part.visible.length),result),direct)
        }
        return null
    }
}
