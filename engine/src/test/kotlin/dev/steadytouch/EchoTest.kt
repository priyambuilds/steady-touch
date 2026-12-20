package dev.steadytouch

import kotlin.test.*
import java.io.File

/** Mechanical echo controls. These cannot establish semantic understanding. */
class EchoTest{
    @Test fun alternatives(){
        val words=LiveSessionTest.dictionary
        val families=File("../app/src/main/assets/english.txt").useLines { lines->
            lines.map{it.substringBefore(' ')}.filter{w->w.length in 5..9 && w.all{it in 'a'..'z'} &&
                !SentenceContext.protected(w) && w.zipWithNext().any{it.first==it.second}}
                .map{w->val i=w.zipWithNext().indexOfFirst{it.first==it.second}
                    w to (w.take(i)+w[i]+w.drop(i))}
                .filter{!words.prefix(it.second) && !words.known(it.second)}.take(100).toList()
        }
        assertEquals(100,families.size)
        var hits=0
        for((word,miss) in families){
            fun plan(last:String,saved:Set<String> = emptySet()):ParagraphReview.Plan?{
                val text="the $miss is here.\nsee it.\nlook for the $last "
                val spans=Regex("[a-z]+").findAll(text).map{SentenceTrack.Span(it.value,it.value,emptyList())}.toList()
                val s=SentenceTrack.Snapshot(text,spans,""," ")
                return ParagraphReview.plan(s,DraftLedger().update(s),words,saved)
            }
            if(plan(word)?.direct==true)hits++
            assertFalse(plan("it")?.direct==true)
            assertFalse(plan("notebook")?.direct==true)
            assertNull(plan(word,setOf(miss)))
        }
        println("echo families=100 direct=$hits")
        assertEquals(100,hits)
    }
}
