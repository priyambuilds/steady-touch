package dev.steadytouch

/** Errors in output relative to the target. Alignment cannot establish physical intent. */
data class LabErrors(val extra:Int=0,val missing:Int=0,val wrong:Int=0) {
    val total get()=extra+missing+wrong
    operator fun plus(other:LabErrors)=LabErrors(extra+other.extra,missing+other.missing,wrong+other.wrong)
}

/** Prefer a match or substitution, then a missing character, then an extra one on ties. */
fun labErrors(target:String,output:String):LabErrors {
    var row=Array(output.length+1) { LabErrors(extra=it) }
    for((i,expected) in target.withIndex()) {
        val next=Array(output.length+1) { LabErrors(missing=i+1) }
        for((j,actual) in output.withIndex()) {
            val diagonal=if(expected==actual) row[j] else row[j]+LabErrors(wrong=1)
            val missing=row[j+1]+LabErrors(missing=1)
            val extra=next[j]+LabErrors(extra=1)
            next[j+1]=when {
                diagonal.total<=minOf(missing.total,extra.total) -> diagonal
                missing.total<=extra.total -> missing
                else -> extra
            }
        }
        row=next
    }
    return row.last()
}
