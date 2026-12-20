package dev.steadytouch

/** Stateless, local, limited to text supplied by the current composition. */
object SentenceAssist {
    const val LIMIT=72
    const val TOKENS=12
    fun supported(input:String)=input.length in 1..LIMIT && input.first()!=' ' &&
        input.all { it in 'a'..'z' || it==' ' } && "  " !in input &&
        input.trimEnd().count { it==' ' }<TOKENS && input.split(' ').all { it.length<=20 }

    private val shortWords="a i am an as at be by do go he hi if in is it me my no of on or so to up us we ok oh ho na ja".split(' ').toSet()
    private fun protected(token:String,words:Words)=token in shortWords || words.known(token)

    // Restrict automatic changes to a unique pair with a nearby mistake or missing letter.
    private fun near(raw:String,wanted:String,allowRepeat:Boolean):Boolean {
        if(raw==wanted) return true
        if(raw.length<2 || editDistance(raw,wanted)!=1) return false
        if(raw.length==wanted.length) {
            val i=raw.indices.first { raw[it]!=wanted[it] }
            return (centers.getValue(raw[i])-centers.getValue(wanted[i])).squared<=1.35
        }
        if(raw.length<wanted.length) return raw.length>=3
        return allowRepeat && (1 until raw.length).any { i ->
            raw[i]==raw[i-1] && raw.removeRange(i,i+1)==wanted
        }
    }

    internal fun pair(left:String,right:String,words:Words,repeats:Boolean):String? {
        if(left.length<2 || right.length<2 || left.length+right.length<5) return null
        if(protected(left,words) && protected(right,words)) return null
        val matches=PhraseRescue.pairs.filter { (a,b) ->
            (left==a || !protected(left,words) && near(left,a,repeats)) &&
            (right==b || !protected(right,words) && near(right,b,repeats))
        }
        return matches.singleOrNull()?.joinToString(" ")?.takeUnless { it=="$left $right" }
    }

    fun onSpace(input:String,words:Words,repeats:Boolean):String? {
        if(!supported(input) || input.endsWith(' ')) return null
        val last=input.substringAfterLast(' ')
        if(' ' in input) {
            val previous=input.substringBeforeLast(' ').substringAfterLast(' ')
            pair(previous,last,words,repeats)?.let { return input.dropLast(previous.length+1+last.length)+it }
        }
        val correction=words.repairLanding(last,repeats) ?: words.correction(last)?.takeIf {
            repeats || it.length==last.length
        } ?: return null
        return input.dropLast(last.length)+correction
    }

    /** May revise older words, but the result is always an explicit choice. */
    fun propose(input:String,words:Words?,custom:List<String> = emptyList()):String? {
        if(!supported(input)) return null
        val tokens=input.trimEnd().split(' ')
        val trailing=if(input.endsWith(' ')) " " else ""
        val fixed=tokens.toMutableList()
        if(words!=null) {
            for(i in 1..tokens.lastIndex) {
                val repair=pair(fixed[i-1],fixed[i],words,true)?.split(' ') ?: continue
                fixed[i-1]=repair[0]; fixed[i]=repair[1]
            }
            for(i in fixed.indices) {
                val t=fixed[i]
                if(protected(t,words) || (i==fixed.lastIndex && trailing.isEmpty())) continue
                fixed[i]=words.correction(t) ?: t
            }
        }
        val revised=fixed.joinToString(" ")
        if(revised!=input.trimEnd()) return revised+trailing
        // Complete a phrase at any word boundary, retaining all preceding words.
        for(i in tokens.indices) {
            val prefix=tokens.drop(i).joinToString(" ")+trailing
            val completion=Language.completion(prefix,custom) ?: continue
            val candidate=input.dropLast(prefix.length)+completion
            if(supported(candidate)) return candidate
        }
        val last=tokens.last()
        if(tokens.size>=2) {
            val left=tokens[tokens.lastIndex-1]
            if(words==null || !protected(left,words) || !protected(last,words)) {
                val suffix="$left $last"
                val choice=PhraseRescue.suggest(suffix).firstOrNull { candidate ->
                    val (a,b)=candidate.split(' ')
                    words==null || ((!protected(left,words) || left==a) && (!protected(last,words) || last==b))
                }
                if(choice!=null) return revised.dropLast(suffix.length)+choice+trailing
            }
        }
        val suggestion=words?.suggestion(last) ?: return null
        return revised.dropLast(last.length)+suggestion+trailing
    }

    fun label(input:String,replacement:String):String {
        val a=input.trimEnd().split(' ')
        val b=replacement.trimEnd().split(' ')
        var first=0
        while(first<minOf(a.size,b.size) && a[first]==b[first]) first++
        var end=b.size
        if(a.size==b.size) while(end>first && a[end-1]==b[end-1]) end--
        return b.subList(first,end).joinToString(" ").ifEmpty { replacement.trimEnd() }
    }
}
