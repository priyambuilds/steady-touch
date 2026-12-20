package dev.steadytouch

import kotlin.random.Random
import kotlin.test.*

class HeldOutFlowTest {
    private val prompts=listOf(
        "a violin fell from the shelf.\nthe wood cracked in half.\nwe took it for repair",
        "our ferry came in early.\nwe cycled to the pier.\nthe rain began at dusk",
        "my lamp broke this morning.\ni found a spare bulb.\nnow i can read again"
    )
    private val axes=listOf(Point(-1.0,0.0),Point(1.0,0.0),Point(0.0,-1.0),Point(0.0,1.0))

    @Test fun everyLetter(){
        val words=LiveSessionTest.dictionary
        for(mode in 3..5){
            var comparison=0;var published=0;var raw=0;var immediate=0;var final=0;var worse=0;var exact=0
            for((index,goal) in prompts.withIndex()){
                val r=Random(80391+index*181+mode)
                var axis=axes[mode%4]
                val input=buildString {
                    for(c in goal){
                        val p=centers[c]
                        if(p==null){append(c);continue}
                        if(mode==5 || mode==4 && r.nextDouble()<.34)axis=axes.random(r)
                        val target=p+axis
                        val nearby=centers.keys.filter{it!=c}.sortedBy{(centers.getValue(it)-target).squared}
                        append(nearby.first())
                        if(mode>=4 && r.nextDouble()<.3){
                            if(r.nextBoolean())append(nearby[1])
                            append(nearby.first())
                        }
                    }
                }
                val stream=ContactStream(starter,Options(),words,unified=true)
                val trace=SentenceTrack()
                for((i,c) in input.withIndex()){
                    val tap=centers[c]?.let { pt->Tap(c,i*130L,i*130L+55,List(3){pt}) }
                    stream.push(Contact(c,tap))
                    trace.push(c,tap,0.0,stream.result().output,stream.contenders())
                }
                val live=stream.result().output
                val output=trace.freeze(live)?.let{JointSentence(words).repair(it)}?.text ?: live
                val base=trace.freeze(live)?.let{JointSentence(words,flow=false).repair(it)}?.text ?: live
                comparison+=editDistance(goal,base)
                published+=editDistance(goal,if(ReviewSafety.allows(live,output,emptySet()))output else live)
                assertEquals(2,output.count{it=='\n'})
                val a=editDistance(goal,live)
                val b=editDistance(goal,output)
                raw+=editDistance(goal,input);immediate+=a;final+=b
                if(b>a)worse++
                if(b==0)exact++
            }
            println("unseen=$mode base=$comparison guarded=$published raw=$raw live=$immediate reviewed=$final worse=$worse exact=$exact")
            assertTrue(raw>0)
        }
    }
}
