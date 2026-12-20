package dev.steadytouch
import kotlin.test.*

class DisplacementTest {
    private val words get()=LiveSessionTest.dictionary
    @Test fun export(){
        val scores=assertNotNull(SequenceRepair.displaced("please briing thhe boook"))
        assertEquals(11.96065f,scores[9][10],.0001f)
        assertEquals(-1.3053167f,scores[9][29],.0001f)
    }
    @Test fun shifted(){
        val text="lprsdr vspp lr nrgptr pimvj."
        val spans=text.dropLast(1).split(' ').map { SentenceTrack.Span(it,it,emptyList()) }
        val snap=SentenceTrack.Snapshot(text,spans,"",".")
        val repair=assertNotNull(JointSentence(words).repair(snap))
        assertTrue(editDistance(repair.text,"please call me before lunch.")<8,repair.text)
        val saved=assertNotNull(JointSentence(words,saved=setOf("vspp")).repair(snap))
        assertTrue("vspp" in saved.text)
    }
    @Test fun changingDirections(){
        val pairs=listOf(
            "yjjrr hstfrj tzrw uaqa iowbhb.\nlu fpph tytsmm ujri rbs zfdssdsff.\nbsmoio nw duje yuyuk" to "the garden gate is open.\nmy dog ran into the street.\nhelp me find him",
            "fbbw hiid opod kjkqrw qfquub.\nlolpwzszwewr azzjr zfgf fgfgwqw drerqruiib.\nj qqjpopk kwwwy tpi iioiyaajsw" to "the bus is late again.\nplease wait at the station.\ni will meet you outside"
        )
        for((raw,target) in pairs){
            val track=SentenceTrack()
            var draft=""
            for(line in raw.lines()){
                val stream=ContactStream(starter,Options(),words,unified=true)
                for((i,c) in line.withIndex()){
                    val tap=centers[c]?.let { p->Tap(c,i*155L,i*155L+62,List(3){p}) }
                    stream.push(Contact(c,tap))
                    track.push(c,tap,0.0,draft+stream.result().output,stream.contenders())
                }
                draft+=stream.result().output
                val snap=assertNotNull(track.freeze(draft))
                val repair=JointSentence(words).repair(snap)
                if(repair!=null){
                    draft=repair.text
                    track.revised(snap,draft,RepairKind.SPACING !in repair.kinds)
                }
                draft+="\n"
                track.push('\n',null,0.0,draft)
            }
            val remaining=editDistance(draft.trimEnd(),target)
            println("all-letter distance=$remaining")
            assertTrue(remaining<editDistance(raw,target))
        }
    }
}
