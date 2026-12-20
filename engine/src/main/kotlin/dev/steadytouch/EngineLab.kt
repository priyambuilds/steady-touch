package dev.steadytouch

data class LabScore(val characters:Int,val raw:Int,val v2:Int,val errors:LabErrors,val undoCount:Int,
                    val adaptive:LabErrors,val aim:LabErrors,val comparisons:Map<LabPolicy,Int>) {
    val v3 get()=errors.total
}
data class Inspection(val taps:String,val baseline:String,val next:LabFrame,val adaptive:LabFrame,val aim:LabFrame,val elapsedUs:Long)
class EngineLab(private val p:Profile,private val opts:Options,private val words:Words?,private val models:V3Models?) {
    val prompts=listOf("meet me","coffee","kal milte hai","vxnp","mnmn","next exam")
    val scores=mutableListOf<LabScore>()
    val frames=mutableListOf<Inspection>()
    private var undoCount=0
    private val samples=mutableListOf<Contact>()
    private var baseline=ContactStream(p,opts,words)
    private var next=SequenceV3(p,opts,models,words)
    private var adaptive=SequenceV3(p,opts,models,words,LabPolicy.ADAPTIVE)
    private var aim=AimDecoder(p,opts,models,words)
    private var generation=0L
    val done get()=scores.size==prompts.size
    val ready get()=models!=null
    fun add(c:Contact) {
        if(done || samples.size>=64) return
        generation++
        samples+=c
        baseline.push(c)
        val result=next.push(c)
        val updated=adaptive.push(c)
        val start=System.nanoTime()
        val predicted=aim.push(c)
        val elapsed=(System.nanoTime()-start)/1000
        frames+=Inspection(samples.joinToString("") { it.key.toString() },baseline.result().output,result,updated,predicted,elapsed)
    }
    fun reset() {
        generation++
        undoCount=0
        frames.clear(); samples.clear()
        baseline=ContactStream(p,opts,words)
        next=SequenceV3(p,opts,models,words)
        adaptive=SequenceV3(p,opts,models,words,LabPolicy.ADAPTIVE)
        aim=AimDecoder(p,opts,models,words)
    }
    fun undo() {
        if(samples.isEmpty()) return
        val remaining=samples.dropLast(1)
        val count=undoCount+1
        reset()
        undoCount=count
        remaining.forEach(::add)
    }
    // Snapshot on the UI thread. Decoding reads only this copy and immutable model inputs.
    fun comparison(): (() -> LabResult)? {
        val f=frames.lastOrNull() ?: return null
        if(done || !ready) return null
        val target=prompts[scores.size]
        val revision=generation
        val contacts=samples.toList()
        val count=undoCount
        return {
            val edits=listOf(LabPolicy.NO_DOUBLE,LabPolicy.NO_CENTER,LabPolicy.NO_FALLBACK,
                LabPolicy.BURST_ONLY,LabPolicy.AGREEMENT_ONLY).associateWith { policy ->
                val decoder=SequenceV3(p,opts,models,words,policy)
                var output=""
                for(c in contacts) output=decoder.push(c).output
                editDistance(target,output)
            }
            LabResult(revision,LabScore(target.length,editDistance(target,f.taps),editDistance(target,f.baseline),
                labErrors(target,f.next.output),count,labErrors(target,f.adaptive.output),labErrors(target,f.aim.output),edits))
        }
    }
    fun accept(result:LabResult) {
        if(generation!=result.generation || done) return
        scores+=result.score
        reset()
    }
    fun submit() { comparison()?.invoke()?.let(::accept) }
    fun total(policy:LabPolicy)=scores.sumOf { it.comparisons.getValue(policy) }
    fun report()="lab submitted=${scores.size} contacts=${frames.size} ready=$ready characters=${scores.sumOf { it.characters }} "+
        "raw=${scores.sumOf { it.raw }} v2=${scores.sumOf { it.v2 }} v3=${scores.sumOf { it.v3 }} "+
        "extra=${scores.sumOf { it.errors.extra }} missing=${scores.sumOf { it.errors.missing }} "+
        "wrong=${scores.sumOf { it.errors.wrong }} undo=${scores.sumOf { it.undoCount }} "+
        "adaptive=${scores.sumOf { it.adaptive.total }} aExtra=${scores.sumOf { it.adaptive.extra }} "+
        "aMissing=${scores.sumOf { it.adaptive.missing }} aWrong=${scores.sumOf { it.adaptive.wrong }} "+
        "noDouble=${total(LabPolicy.NO_DOUBLE)} noCenter=${total(LabPolicy.NO_CENTER)} "+
        "noFallback=${total(LabPolicy.NO_FALLBACK)} burstOnly=${total(LabPolicy.BURST_ONLY)} "+
        "agreementOnly=${total(LabPolicy.AGREEMENT_ONLY)} "+
        "aim=${scores.sumOf { it.aim.total }} aimExtra=${scores.sumOf { it.aim.extra }} "+
        "aimMissing=${scores.sumOf { it.aim.missing }} aimWrong=${scores.sumOf { it.aim.wrong }}"
}
data class LabResult(val generation:Long,val score:LabScore)
