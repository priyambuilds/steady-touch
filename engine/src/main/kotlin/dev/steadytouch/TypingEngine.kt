package dev.steadytouch

/** Translates the sequence decoder into edits on an explicitly owned suffix.
 * Never reads a host editor. A missing model falls back to the local physical filter. */
class TypingEngine(private val profile:Profile?,private val options:Options=Options(),
                   private val models:V3Models?=if(profile==null) null else V3Models.bundled,
                   legacy:Boolean=false,old:Boolean=false,verifier:SentenceVerifier?=null,
                   phrases:()->List<String> = { emptyList() }) {
    private val live=if(!legacy && !old) LiveSession(verifier,phrases) else null
    var liveUndo:String?=null
        private set
    fun contenders():List<String> = stream?.alternatives().orEmpty()
        .filter { it.cost<=1.8 }.map { it.text }.distinct().take(4)
    fun reject(text:String) { clear(); live?.reject(text) }
    private val fallback=if(legacy || models==null) IntentEngine(profile,options,old) else null
    private var state=AdaptiveContext()
    private var stream:SequenceV3?=null
    private var emitted=""
    private var count=0
    private var last:Tap?=null
    private data class Landing(val key:Char,val time:Long,val end:Long,val prefix:String)
    private val recent=ArrayDeque<Landing>()

    // A fast return to the same dominant key can explain an initial miss and a later excursion.
    private fun returnGroup(t:Tap,before:String,owned:String?,words:Words?,risk:Double):Char? {
        if(!options.repeats || !options.aim || risk>=.35 || owned==null ||
            last?.let { t.down-it.up>230 }==true) recent.clear()
        if(!options.repeats || !options.aim || risk>=.35 || owned==null) return null
        recent.addLast(Landing(t.key,t.down,t.up,before))
        if(recent.size>8) recent.removeFirst()
        while(recent.isNotEmpty() && t.up-recent.first().time>900) recent.removeFirst()
        if(recent.size<5) return null
        if(recent.zipWithNext().count { (a,b) -> b.time-a.end>145 }>1) return null
        val keys=recent.map { it.key }
        val dominant=t.key
        // Require a majority, a return from an excursion and more than one
        // neighboring key. An alternating pair or an ordinary double is insufficient.
        val hits=keys.count { it==dominant }
        val first=keys.indexOf(dominant)
        if(hits*5<keys.size*3 || keys.toSet().size<3 ||
            keys.drop(first+1).dropLast(1).none { it!=dominant }) return null
        val origin=centers.getValue(dominant)
        if(keys.any { (centers.getValue(it)-origin).squared>4.01 }) return null
        if(words?.known(keys.joinToString(""))==true || words?.known(before+dominant)==true ||
            words?.known(before)==true || words?.known(keys.take(3).joinToString(""))==true) return null
        return dominant
    }
    var revision:Revision?=null
        private set
    var feedback:Feedback?=null
        private set
    var alternative:Char?=null
        private set
    val unfamiliar get()=state.unfamiliar
    val stability get()=fallback?.stability ?: state.instability
    val drift get()=fallback?.drift ?: state.shift
    private fun resetToken() {
        recent.clear()
        stream=null; emitted=""; count=0; last=null
        revision=null; feedback=null; alternative=null
    }
    fun clear() { live?.reset(); liveUndo=null; fallback?.clear(); resetToken(); state=AdaptiveContext() }
    fun boundary() { live?.split(); fallback?.boundary(); resetToken(); state.boundary() }

    fun decide(t:Tap,risk:Double=0.0,double:Boolean?=null,owned:String?=null,words:Words?=null):Decision {
        liveUndo=null
        val session=live
        if(session==null || owned==null || profile==null || words==null || !options.aim ||
            options.strength<=0 || t.overlap || risk !in 0.0..<.8 || t.key !in centers ||
            t.points.size<3 || t.points.any { !it.squared.isFinite() } || t.down<0 || t.up<t.down ||
            (last?.up ?: 0L)>t.down || (owned.isNotEmpty() && !Composition.supported(owned))) {
            session?.reset()
            return physical(t,risk,double,owned,words)
        }
        val source=session.source(owned)
        session.observe(t,words,risk)
        val result=physical(t,risk,words.likelyDouble(source,t.key),source,words)
        val change=revision
        val raw=when {
            change!=null -> source.dropLast(change.from.length)+change.to
            result is Decision.Suppress -> source
            result is Decision.Replace -> source+result.key
            else -> source+t.key
        }
        val shown=session.update(raw,stream?.alternatives().orEmpty(),
            words,options.repeats,t,emitted.length)
        val expected=when {
            change!=null && owned.endsWith(change.from) -> owned.dropLast(change.from.length)+change.to
            change!=null -> null
            result is Decision.Suppress -> owned
            result is Decision.Replace -> owned+result.key
            else -> owned+t.key
        }
        if(shown!=expected && Composition.supported(shown)) {
            revision=Revision(owned,shown)
            if(shown!=raw) liveUndo=raw
            else if(change==null) liveUndo=owned+t.key
            alternative=null
            feedback=null
        }
        return result
    }

    private fun physical(t:Tap,risk:Double,double:Boolean?,owned:String?,words:Words?):Decision {
        val p=profile ?: return Decision.Keep(t.key)
        if(t.key !in centers || t.overlap || t.points.size<3 || t.points.any { !it.squared.isFinite() } ||
            t.down<0 || t.up<t.down || risk !in 0.0..1.0 || risk>=.8 || options.strength<=0 ||
            (!options.aim && !options.repeats) || (last?.up ?: 0L)>t.down) {
            clear()
            return Decision.Keep(t.key)
        }
        fallback?.let {
            val result=it.decide(t,risk,double,owned,words)
            revision=it.revision; feedback=it.feedback; alternative=it.alternative
            return result
        }
        revision=null; feedback=null; alternative=null
        if(count>=64 || emitted.length>=20 || last?.let { t.down-it.up>600 }==true || (owned!=null && !owned.endsWith(emitted))) resetToken()
        val previous=last
        state.observe(t,p,risk)
        val decoder=stream ?: SequenceV3(p,options,models,words,LabPolicy.UNIFIED,state).also { stream=it }
        val before=emitted
        val group=returnGroup(t,before,owned,words,risk)
        if(group!=null && before.isNotEmpty()) {
            val prefix=recent.first().prefix
            if(before.startsWith(prefix) && before.length-prefix.length in 1..4 && owned?.endsWith(before)==true &&
                words?.likelyDouble(prefix,group)!=true) {
                resetToken()
                revision=Revision(before,prefix+group)
                return Decision.Suppress
            }
        }
        val next=decoder.push(Contact(t.key,t,risk)).output
        last=t; count++
        emitted=next
        if(next==before+t.key) return Decision.Keep(t.key)
        if(next==before && before.isNotEmpty()) {
            feedback=previous?.let { Feedback.Repeat(t.key,t.down-it.up) }
            return Decision.Suppress
        }
        if(next.length==before.length+1 && next.startsWith(before)) {
            feedback=Feedback.Aim(t.key,next.last(),t.at(p.mode))
            return Decision.Replace(next.last())
        }
        // An editor may only replace text still in our current composing region.
        if(owned!=null && before.isNotEmpty() && owned.endsWith(before) && next.isNotEmpty()) {
            revision=Revision(before,next)
            return Decision.Suppress
        }
        resetToken()
        return Decision.Keep(t.key)
    }

    fun onSpace(token:String,words:Words?,separator:Char=' '):String? {
        if(profile==null || !options.aim || options.strength<=0 || words==null) return null
        val session=live ?: return SentenceAssist.onSpace(token,words,options.repeats)
        val original=session.source(token)
        val corrected=session.boundary(token,words,options.repeats,separator)
        liveUndo=when {
            corrected!=original -> original
            corrected!=token -> token
            else -> null
        }
        return corrected.takeIf { liveUndo!=null }
    }
}
