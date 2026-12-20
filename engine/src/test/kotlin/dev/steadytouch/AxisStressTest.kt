package dev.steadytouch

import kotlin.random.Random
import kotlin.test.*

class AxisStressTest {
    private val prompts=listOf(
        "the train is full today.\nplease find another seat.\nwe should get there soon",
        "your jacket is on the chair.\ncheck the front pocket.\nthere is a ticket inside",
        "my brother called last night.\nhe found a good job.\nwe are happy for him",
        "we can take a break.\nthere is a cafe nearby.\nlet us get some tea",
        "the game starts after school.\nbring a bottle of water.\nwe can walk there together",
        "the doctor is busy today.\nplease come back tomorrow.\nthe office opens at nine"
    )
    private val axes=listOf(Point(-1.0,0.0),Point(1.0,0.0),Point(0.0,-1.0),Point(0.0,1.0))

    @Test fun everyLetter(){
        val words=LiveSessionTest.dictionary
        for(mode in 0..5){
            var raw=0;var immediate=0;var final=0;var worse=0;var exact=0
            for((index,goal) in prompts.withIndex()){
                val r=Random(88231+index*181+mode)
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
                assertEquals(2,output.count{it=='\n'})
                val a=editDistance(goal,live)
                val b=editDistance(goal,output)
                raw+=editDistance(goal,input);immediate+=a;final+=b
                if(b>a)worse++
                if(b==0)exact++
            }
            println("axis=$mode raw=$raw live=$immediate reviewed=$final worse=$worse exact=$exact")
            assertTrue(final<immediate)
        }
    }
}
