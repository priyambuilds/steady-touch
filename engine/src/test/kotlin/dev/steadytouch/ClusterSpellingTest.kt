package dev.steadytouch

import kotlin.test.*

class ClusterSpellingTest {
    private val words get()=LiveSessionTest.dictionary
    private val cases=listOf(
        "hheelllooo" to "hello",
        "heklklo" to "hello",
        "help mmee" to "help me",
        "hheelllooo hooww aarree yyoouu" to "hello how are you",
        "hello how are yyoouu" to "hello how are you",
        "pleeaasse hheelpp me" to "please help me",
        "coffee book mmeettiinngg ttoommorrrrow" to "coffee book meeting tomorrow",
        "can you pleeaasse heekpp ne" to "can you please help me"
    )
    private fun output(input:String,step:Long=300,options:Options=Options()):String {
        val events=input.mapIndexed { i,k ->
            val time=i*step
            Contact(k,if(k==' ') null else Tap(k,time,time+70,List(3){centers.getValue(k)}))
        }
        return replayContacts(events,starter,options,words,unified=true).output
    }
    @Test fun noisyWords() {
        val failures=cases.mapNotNull { (raw,expected) ->
            val got=output(raw)
            if(got==expected) null else "$raw -> $got (suggestion: ${SentenceAssist.propose(got,words)})"
        }
        assertTrue(failures.isEmpty(),failures.joinToString(" / "))
    }
    @Test fun dictionaryStress() {
        // Deterministic in-vocabulary stress test. No editor text or user traces.
        val sample=java.io.File("../app/src/main/assets/english.txt").useLines { lines ->
            lines.map { it.substringBefore(' ') }.filter { w ->
                w.length in 4..9 && w.all { it in 'a'..'z' } && w.toSet().size>=3
            }.take(500).toList()
        }
        var clean=0
        var mixedExact=0
        var mixedWorse=0
        var mixedEdits=0
        var exact=0
        var worse=0
        var edits=0
        for((i,w) in sample.withIndex()) {
            if(output(w)!=w) clean++
            val first=i%w.length
            val second=(first+w.length/2)%w.length
            val noisy=buildString {
                w.forEachIndexed { j,c -> append(c); if(j==first || j==second) append(c) }
            }
            val mixed=buildString {
                w.forEachIndexed { j,c ->
                    append(c)
                    if(j==first) append(c)
                    if(j==second) append(words.neighbors(c).sorted().let { it[i%it.size] })
                }
            }
            val mixedDistance=editDistance(output(mixed),w)
            mixedEdits+=mixedDistance
            if(mixedDistance==0) mixedExact++
            if(mixedDistance>2) mixedWorse++
            val distance=editDistance(output(noisy),w)
            if(distance==0) exact++
            if(distance>2) worse++
            edits+=distance
        }
        println("mixedExact=$mixedExact mixedWorse=$mixedWorse mixedEdits=$mixedEdits")
        println("samples=${sample.size} cleanChanged=$clean noisyExact=$exact worse=$worse remainingEdits=$edits")
        assertEquals(500,sample.size)
        assertEquals(0,clean)
        assertTrue(edits<sample.size*2)
        assertTrue(mixedEdits<sample.size*2)
    }
    @Test fun variedIntervals() {
        // Separate sample with irregular timing, non-centred contacts and varied
        // extra-tap counts. Report failures even if overall edit distance improves.
        val random=kotlin.random.Random(325)
        val sample=java.io.File("../app/src/main/assets/english.txt").useLines { lines ->
            lines.map { it.substringBefore(' ') }.filter { w ->
                w.length in 4..9 && w.all { it in 'a'..'z' } && w.toSet().size>=3
            }.drop(500).take(500).toList()
        }
        var exact=0
        var worse=0
        var remaining=0
        var original=0
        for(w in sample) {
            var time=0L
            val contacts=mutableListOf<Contact>()
            fun land(k:Char,extra:Boolean) {
                time+=if(extra) random.nextLong(20,145) else random.nextLong(50,300)
                val point=centers.getValue(k)+Point(random.nextDouble(-.36,.36),random.nextDouble(-.3,.3))
                val t=Tap(k,time,time+random.nextLong(45,140),List(3){point})
                contacts+=Contact(k,t)
                time=t.up
            }
            for(c in w) {
                land(c,false)
                if(random.nextDouble()<.4) repeat(random.nextInt(1,4)) {
                    land(if(random.nextBoolean()) c else words.neighbors(c).sorted().random(random),true)
                }
            }
            val goal=editDistance(w,replayContacts(contacts,starter,Options(),words,unified=true).output)
            val before=contacts.size-w.length
            if(goal==0) exact++
            if(goal>before) worse++
            original+=before
            remaining+=goal
        }
        println("varied samples=${sample.size} raw=$original output=$remaining exact=$exact worse=$worse")
        assertTrue(remaining<original)
    }
    @Test fun stillLiteral() {
        for(word in listOf("book","coffee","meeting","tomorrow","cooooool","hiiii","aaaaa","mnmn","achha","priyam","kal milte hai","cool","balloon","committee","bookkeeper","happy","school","letter","little","mississippi","hello there"))
            assertEquals(word,output(word),word)
        assertEquals("board ",output("booard "))
        assertEquals("board",output("bbooarddd"))
        assertEquals("hheelllooo",output("hheelllooo",step=550))
        assertEquals("hheelllooo",output("hheelllooo",options=Options(repeats=false)))
    }
}
