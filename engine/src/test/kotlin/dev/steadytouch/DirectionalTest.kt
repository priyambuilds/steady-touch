package dev.steadytouch

import kotlin.random.Random
import kotlin.test.*

/** Continuous coordinates before key assignment. Synthetic stress only. */
class DirectionalTest {
    private val prompts=listOf(
        "the bakery opens at sunrise.\nbring a bag for the rolls.\nwe can walk back together",
        "our flight was delayed again.\nleave the key under the mat.\nplease feed the cat tonight",
        "the music stopped suddenly.\ncheck the cable behind the desk.\nturn the speaker on again",
        "we packed the tent last night.\nthere was rain in the valley.\nthe path is still wet",
        "my bike has a flat tire.\nplease wait near the bridge.\ni need a few more minutes",
        "there are clouds over the hills.\ntake your jacket and boots.\nwe might see snow today"
    )
    private fun contacts(goal:String,seed:Int):List<Contact>{
        val r=Random(seed)
        val result=mutableListOf<Contact>()
        val axes=listOf(Point(1.0,0.0),Point(-1.0,0.0),Point(0.0,1.0),Point(0.0,-1.0))
        var axis=axes.random(r)
        var time=0L
        fun jitter()=Point(r.nextDouble(-.29,.29),r.nextDouble(-.29,.29))
        fun land(pt:Point,burst:Boolean){
            time+=if(burst)r.nextLong(12,85) else r.nextLong(45,290)
            val down=time
            time+=r.nextLong(31,129)
            val end=pt+jitter()
            val key=centers.minBy { (it.value-pt).squared }.key
            result+=Contact(key,Tap(key,down,time,listOf(pt,end,(pt+end)*.5)))
        }
        for(token in Regex("[a-z]+|.|\n").findAll(goal).map{it.value}){
            if(token.first() !in 'a'..'z'){
                repeat(if(token!=" ")1 else when(r.nextInt(9)){0->0;1->2;else->1}){
                    result+=Contact(token.first(),null)
                    time+=140
                }
                continue
            }
            val start=result.size
            for(c in token){
                if(r.nextDouble()<.12)continue
                if(r.nextDouble()<.37)axis=axes.random(r)
                val origin=centers.getValue(c)
                val hit=origin+jitter()+axis*r.nextDouble(.04,1.17)
                land(hit,false)
                when(r.nextInt(6)){
                    0->repeat(r.nextInt(1,4)){land(hit+jitter(),true)}
                    1->{land(origin-axis*.83,true);land(origin+jitter(),true)}
                }
            }
            // Every word must be corrupted, even a one-letter word.
            if(result.size==start || result.drop(start).map{it.key}.joinToString("")==token)
                repeat(2){land(centers.getValue(token.last())+axis*.9,true)}
        }
        return result
    }

    // Encode each distinct word as one symbol so insertion or deletion of
    // a separator cannot shift all subsequent word comparisons.
    private fun tokenErrors(a:String,b:String):Int {
        val ids=mutableMapOf<String,Char>()
        fun encode(text:String)=Regex("[a-z]+").findAll(text).map {
            ids.getOrPut(it.value){('A'.code+ids.size).toChar()}
        }.joinToString("")
        return editDistance(encode(a),encode(b))
    }

    // New prompts reserved until after the V30 APK was built. Use a fresh
    // immediate decoder per line, retaining only paragraph evidence between lines.
    @Test fun repeatedReview(){
        val fresh=listOf(
            "the flowers need water.\nfill the green bucket.\nleave it beside the gate",
            "her glasses are missing.\ncheck the bedroom shelf.\nthey might be in a bag",
            "the soup is too hot.\nlet it cool down.\nwe can eat in a minute",
            "did you find the keys.\nlook inside the car.\nplease lock the front door",
            "the paint is still wet.\ndo not touch the wall.\nopen both windows",
            "the shop closes early.\ncall before you leave.\nbring cash for the ride"
        )
        val words=LiveSessionTest.dictionary
        var raw=0;var live=0;var after=0;var changes=0;var worse=0;var exact=0
        for((id,goal) in fresh.withIndex())repeat(5){seed->
            val track=SentenceTrack()
            var draft=""
            var initial=""
            var input=""
            for((i,line) in goal.lines().withIndex()){
                val stream=ContactStream(starter,Options(),words,unified=true)
                val sequence=contacts(line,79000+id*200+seed*5+i)
                for(c in sequence){
                    stream.push(c)
                    input+=c.key
                    track.push(c.key,c.tap,0.0,draft+stream.result().output,stream.contenders())
                }
                initial+=stream.result().output
                draft+=stream.result().output
                if(i<2){
                    input+="\n";initial+="\n";draft+="\n"
                    track.push('\n',null,0.0,draft)
                }
                val frozen=track.freeze(draft) ?: continue
                val repair=JointSentence(words).repair(frozen) ?: continue
                assertEquals(i.coerceAtMost(1)+1,repair.text.count{it=='\n'})
                draft=repair.text
                track.revised(frozen,draft,RepairKind.SPACING !in repair.kinds)
                changes++
            }
            raw+=editDistance(input,goal)
            val a=editDistance(initial,goal)
            val b=editDistance(draft,goal)
            live+=a;after+=b
            if(b>a)worse++
            if(b==0)exact++
        }
        println("repeated n=30 raw=$raw live=$live after=$after changes=$changes worse=$worse exact=$exact")
        assertTrue(changes>0 && after<live && live<raw)
    }

    @Test fun sustainedDrift(){
        val words=LiveSessionTest.dictionary
        var raw=0;var live=0;var final=0;var worse=0;var exact=0;var improved=0
        var count=0;var liveWords=0;var finalWords=0;var wordHarm=0;var clean=0
        for((j,goal) in prompts.withIndex())repeat(4){seed->
            if(seed==0){
                val clear=goal.mapIndexed { i,c-> Contact(c,centers[c]?.let { pt ->
                    Tap(c,i*165L,i*165L+60,List(3){pt})
                }) }
                val replay=ContactStream(starter,Options(),words,unified=true)
                val control=SentenceTrack()
                for(c in clear){
                    replay.push(c)
                    control.push(c.key,c.tap,0.0,replay.result().output,replay.contenders())
                }
                val shown=replay.result().output
                val checked=control.freeze(shown)?.let { JointSentence(words).repair(it) }?.text ?: shown
                if(checked==goal)clean++
            }
            val events=contacts(goal,5211+17*j+seed)
            val stream=ContactStream(starter,Options(),words,unified=true)
            val track=SentenceTrack()
            for(c in events){
                stream.push(c)
                track.push(c.key,c.tap,0.0,stream.result().output,stream.contenders())
            }
            val before=stream.result().output
            val after=track.freeze(before)?.let { JointSentence(words).repair(it) }?.text ?: before
            count+=Regex("[a-z]+").findAll(goal).count()
            val left=tokenErrors(before,goal)
            val right=tokenErrors(after,goal)
            liveWords+=left;finalWords+=right
            if(right>left)wordHarm++
            val a=editDistance(before,goal)
            val b=editDistance(after,goal)
            raw+=editDistance(events.map{it.key}.joinToString(""),goal)
            live+=a;final+=b
            if(b>a)worse++
            if(b<a)improved++
            if(b==0)exact++
        }
        println("directional n=24 raw=$raw live=$live final=$final worse=$worse improved=$improved exact=$exact")
        println("words=$count liveWords=$liveWords finalWords=$finalWords wordHarm=$wordHarm clean=$clean")
        assertTrue(raw>prompts.sumOf{it.length}*2)
        assertEquals(prompts.size,clean)
        assertTrue(finalWords<liveWords)
        assertTrue(final<938, "Must improve over V26 on the same fixed directional trials")
        assertTrue(final<=live && live<raw)
    }
}
