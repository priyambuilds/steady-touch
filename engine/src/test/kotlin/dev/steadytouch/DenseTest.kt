package dev.steadytouch
import kotlin.test.*

class DenseTest {
    @Test fun everyWordDamaged() {
        val words=LiveSessionTest.dictionary
        val cases=listOf(
            "csn ypu meey mr im tge meerimg.\nplrase brimg ypur notrs tp tje offuce.\nwr wikl starr aftet lunvh" to "can you meet me in the meeting.\nplease bring your notes to the office.\nwe will start after lunch",
            "caan yoiu meeet mee inn tje meeetinng.\npleasse sennd mr tge reporrt befote lunnh.\nii wikl bringg tge cofffee" to "can you meet me in the meeting.\nplease send me the report before lunch.\ni will bring the coffee",
            "myy sistwr iss waitimg outsife tje librsry.\ncoild yiu brimg somw watrr tp thr kitchrn.\nww shoukd leavve earlt tomorow" to "my sister is waiting outside the library.\ncould you bring some water to the kitchen.\nwe should leave early tomorrow",
            "cazanbn toioy mswrt s ibn ttbhesemmereeefinnt.\nleasw brunnf  toioyrernnfees ttko thhw iofffjxce.\nwwe wuiop ssftqt afgftyteee lubcgh" to "can you meet me in the meeting.\nplease bring your notes to the office.\nwe will start after lunch",
            "wwe dhudxd ftamw fbhe yrqiinroio tthjhese cxcjfyy.\nmmg  siuiyrrtr  bneeddss s fjixckkwr cfkor rommprtow.\npladsre  cxcamm whrnmngouhuwt gions" to "we should take the train to the city.\nmy sister needs a ticket for tomorrow.\nplease call when you get home",
            "yhee vhe bkooo  iizs k thhe trtqbhbm.\ncfcuull  tyou ninhzonm azrwrer rtoo ttheejurheenn.\nqewebneeed ytpleqgv vgode eijinbnnnrr" to "the blue book is on the table.\ncould you bring some water to the kitchen.\nwe need to leave before dinner"
        )
        var remaining=0
        for((i,pair) in cases.withIndex()){
            val (raw,target)=pair
            val stream=ContactStream(starter,Options(),words,unified=true)
            val track=SentenceTrack()
            raw.forEachIndexed { i,c ->
                val tap=centers[c]?.let { p -> Tap(c,i*165L,i*165L+60,List(3){p}) }
                stream.push(Contact(c,tap))
                track.push(c,tap,0.0,stream.result().output,stream.contenders())
            }
            val live=stream.result().output
            val snapshot=assertNotNull(track.freeze(live))
            val result=JointSentence(words).repair(snapshot)?.text ?: live
            val errors=editDistance(result,target)
            assertTrue(errors<=editDistance(live,target))
            if(i==0) assertTrue(result.startsWith("can you meet me in the meeting."))
            if(i>=3){
                assertTrue(editDistance(raw,target)>target.length/2)
                remaining+=errors
            }
            println("fixture=$i remaining=$errors")
        }
        assertTrue(remaining<161)
    }

    @Test fun protectVocabularyAndIncompleteWords(){
        val words=LiveSessionTest.dictionary
        for(text in listOf("the worl is here. s","the worl is here. see it. op","the worl is here. see it. open th")){
            val spans=text.split(' ').map { it.trimEnd('.') }.map { SentenceTrack.Span(it,it,emptyList()) }
            assertNull(JointSentence(words).repair(SentenceTrack.Snapshot(text,spans,"","")))
        }
        val names=listOf("xyyra","brunnf","meerimg","tp","qeez")
        val draft=SentenceTrack.Snapshot(names.joinToString(" "),names.map { SentenceTrack.Span(it,it,emptyList()) },"","")
        assertNull(JointSentence(words,saved=names.toSet()).repair(draft))

    }
}
