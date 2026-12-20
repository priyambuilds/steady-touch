package dev.steadytouch

/** Session-only. A manually erased, literal edge tap and its replacement must
 * agree three times. Never use a spelling guess as a supervision label. */
class CorrectionHistory {
    private var last:Tap?=null
    private var deleted:Tap?=null
    private val confirmations=mutableMapOf<Pair<Char,Char>,Int>()
    fun clear() { last=null; deleted=null; confirmations.clear() }
    fun erased() { deleted=last; last=null }
    fun literal(t:Tap,mode:Int):Feedback.Aim? {
        val prior=deleted
        deleted=null
        last=t.takeUnless { it.overlap }
        if(prior==null || t.overlap || t.down-prior.up !in 0..1700 || t.key==prior.key) return null
        val origin=centers[t.key] ?: return null
        if((origin-centers.getValue(prior.key)).squared>1.6 ||
            (t.at(mode)-origin).squared>.13 || (prior.at(mode)-origin).squared>.48) return null
        val pair=prior.key to t.key
        val n=(confirmations[pair] ?: 0)+1
        confirmations[pair]=n%3
        return if(n%3==0) Feedback.Aim(prior.key,t.key,prior.at(mode)) else null
    }
}
