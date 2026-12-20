package dev.steadytouch

/** One editor and paragraph, held in memory. No Android handles or absolute times. */
class DraftLedger {
    class Evidence(val id:Long,val literal:Char,val alternatives:Map<Char,Double>)
    class Span(val id:Long,val revision:Long,val surface:String,val origins:List<Evidence>,
               val alternatives:List<String>,val locked:Boolean=false)
    class View(val epoch:Long,val version:Long,val text:String,val spans:List<Span>)
    private var serial=0L
    private var epoch=0L
    private var version=0L
    private var current=View(0,0,"",emptyList())
    private val word=Regex("[a-z]+")
    fun view()=current
    fun clear(){
        epoch++
        current=View(epoch,++version,"",emptyList())
    }
    fun update(snapshot:SentenceTrack.Snapshot,automatic:Boolean=false):View{
        val text=snapshot.text
        if(!Composition.supported(text)){clear();return current}
        val old=current
        if(Composition.start(text)!=Composition.start(old.text))clear()
        val before=current.spans
        val next=snapshot.spans
        val left=before.zip(next).takeWhile{it.first.surface==it.second.visible}.size
        val right=before.asReversed().zip(next.asReversed()).takeWhile{it.first.surface==it.second.visible}
            .size.coerceAtMost(minOf(before.size,next.size)-left)
        val group=before.drop(left).dropLast(right).flatMap{it.origins}.distinctBy{it.id}
        val sameCount=before.size==next.size
        val records=next.mapIndexed { i,s ->
            val prior=when{
                i<left -> before[i]
                i>=next.size-right -> before[i+before.size-next.size]
                sameCount -> before[i]
                else -> null
            }
            val origins=when {
                prior!=null && (automatic || prior.surface==s.visible && text.startsWith(old.text)) -> prior.origins
                automatic -> group
                else -> s.taps.mapIndexed { j,c ->
                    prior?.origins?.getOrNull(j)?.takeIf{it.literal==c} ?:
                        Evidence(++serial,c,s.landings.getOrNull(j).orEmpty())
                }
            }
            val readings=(listOf(s.taps)+s.alternatives+listOfNotNull(prior?.surface)+prior?.alternatives.orEmpty()).distinct().take(8)
            val stable=prior!=null && prior.surface==s.visible && origins==prior.origins
            Span(prior?.id ?: ++serial,if(stable)prior!!.revision else ++serial,s.visible,origins,readings,prior?.locked==true)
        }
        if(records.size>97 || records.sumOf{it.origins.size}>2048 ||
            word.findAll(text).map{it.value}.toList().takeLast(records.size)!=records.map{it.surface}){
            clear();return current
        }
        if(!automatic && !text.startsWith(old.text))epoch++
        current=View(epoch,++version,text,records)
        return current
    }
}
