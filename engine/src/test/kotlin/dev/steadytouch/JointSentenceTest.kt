package dev.steadytouch

import kotlin.test.*

class JointSentenceTest {
    private val words get()=LiveSessionTest.dictionary
    private fun score(input:String):Pair<String,String> {
        val stream=ContactStream(starter,Options(),words,unified=true)
        val track=SentenceTrack()
        for((i,c) in input.withIndex()) {
            val tap=centers[c]?.let { pt -> Tap(c,i*150L,i*150L+61,List(3){pt}) }
            stream.push(Contact(c,tap))
            track.push(c,tap,0.0,stream.result().output,stream.contenders())
        }
        val before=stream.result().output
        val after=track.freeze(before)?.let { JointSentence(words).repair(it) }?.text ?: before
        return before to after
    }
    @Test fun paired() {
        val lines=listOf(
            "caan yoiu meeet mee inn tje meeetinng" to "can you meet me in the meeting",
            "cazn yoiou plese hvhelp mmmme wawith ths net meetttting" to "can you please help me with the next meeting",
            "pleaase cawall mme whek ygyou eeach ther stgation" to "please call me when you reach the station",
            "th wold isss hete. kpen tne atmas" to "the world is here. open the atlas",
            "cawn  yoouy  plkease hewlmp mee wqwith tythhe nnewextgmeeeetinng" to "can you please help me with the next meeting",
            "mmmy trraijin willl aarrikivveatttyhve statioonn  soo" to "my train will arrive at the station soon",
            "couuld ypu brringg somw waterrto tthe kitcgen" to "could you bring some water to the kitchen",
            "pplleasee seendd mme tje reeportbefoore lunxh" to "please send me the report before lunch",
            "ii wwiiill briing thhe cooffffee annd tthe boooks tomorrrow" to "i will bring the coffee and the books tomorrow",
            "we shoukd meeetouutside tge librray aftter schooool" to "we should meet outside the library after school",
            "can you meet me in the meeting" to "can you meet me in the meeting",
            "please bring the coffee and the books" to "please bring the coffee and the books"
        )
        var old=0; var new=0
        for((a,b) in lines) {
            val (before,after)=score(a)
            old+=editDistance(before,b)
            new+=editDistance(after,b)
            println("$before -> $after")
            if(a==b) assertEquals(b,after)
        }
        assertTrue(new<old && new<=12)
        println("before=$old after=$new")
    }

    @Test fun torchParity() {
        val x=assertNotNull(SequenceRepair.sentence("please briing thhe boook"))
        assertEquals(10.804889f,x[9][10],.0001f)
        assertEquals(-4.564534f,x[9][29],.0001f)
    }
}
