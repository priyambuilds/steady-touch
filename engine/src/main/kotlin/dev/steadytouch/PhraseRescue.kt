package dev.steadytouch

import kotlin.math.abs
import kotlin.math.min

/** Small, reviewable offline phrase prior. This lexicon is independent of practice prompts. */
object PhraseRescue {
    private val phrases = """
        good morning|good evening|good night|good afternoon|good luck|good job|good idea|good day
        hello there|hello world|hi there|hey there|hey bro|hey man|how are|how is|how much|how long
        thank you|thanks again|thanks bro|thanks man|thanks for|love you|miss you|see you|see ya
        take care|be safe|stay safe|safe travels|see tomorrow|see me|tell me|call me|text me|message me
        help me|let me|give me|send me|show me|meet me|join me|find me|come here|come home|come over
        come back|go home|get home|get back|get well|talk later|talk soon|talk tomorrow|call back
        meet here|meet there|meet tomorrow|meet today|meet at|meet up|meeting today|meeting tomorrow
        can we|can you|are you|you are|you can|you too|you know|where are|where is|what is|what time
        what happened|what about|what are|when are|when will|who is|why are|please call|please help
        please send|please wait|please come|please check|very good|very nice|well done|all good|all right
        no problem|no worries|no thanks|no idea|no way|yes please|yes sir|yes sure|of course|for sure
        sounds good|on my|my way|my name|my phone|my friend|at home|at work|right now|next week
        last night|last week|this morning|this evening|this week|this is|that is|it is|it works|not working
        working fine|almost there|just now|just checking|just testing|try again|wait here|wait for
        for me|for you|to me|to you|with me|with you|need help|need to|want to|have to|will do
        will be|will call|will come|am coming|am fine|am here|am home|am waiting|am going|free now
        coffee shop|coffee break|happy birthday|happy anniversary|happy new|new year|happy holidays
        kya hai|kya hua|kya kar|kar raha|raha hai|kaise ho|theek hai|thik hai|kal milte|milte hain
    """.trimIndent().split('|','\n').map { it.split(' ') }

    private val positions = centers + ('.' to Point(7.9,3.5))
    private fun cost(a:Char,b:Char):Double {
        val d=(positions.getValue(a)-positions.getValue(b)).squared
        return when {
            d==0.0 -> 0.0
            d<=1.35 -> .48
            d<=2.3 -> .86
            else -> 2.3
        }
    }

    // Align one or more nearby contacts to a single intended letter. A double letter may
    // also share one contact, e.g. when a real double was removed by the early repeat filter.
    private fun score(raw:String, word:String):Double {
        if(raw.length<word.length-2 || raw.length>word.length*4) return 50.0
        val n=raw.length
        var prev=DoubleArray(n+1) { if(it==0) 0.0 else 1.3*it }
        for((i,k) in word.withIndex()) {
            val next=DoubleArray(n+1) { 50.0 }
            for(j in 0..n) {
                next[j]=min(next[j],prev[j]+if(i>0 && k==word[i-1]) .51 else 1.45)
                if(j==n) break
                val dist=cost(raw[j],k)
                next[j+1]=minOf(next[j+1],prev[j]+dist,next[j]+1.25)
                if(dist<=.86 && j>0 && cost(raw[j-1],k)<=.86) {
                    val extra=if(raw[j]==raw[j-1]) .075 else .28+dist*.28
                    next[j+1]=min(next[j+1],next[j]+extra)
                }
            }
            prev=next
        }
        return prev[n]
    }

    fun suggest(input:String): List<String> {
        val parts=input.trimEnd().split(' ')
        if(parts.size!=2 || parts.any { it.length !in 2..18 || it.any { c -> c !in positions } }) return emptyList()
        if(parts.sumOf { it.length } < 6 || phrases.contains(parts)) return emptyList()
        val (left,right)=parts
        val a=mutableMapOf<String,Double>()
        val b=mutableMapOf<String,Double>()
        return phrases.mapNotNull { (first,second) ->
            val x=a.getOrPut(first){score(left,first)}
            if(x>first.length*.94) return@mapNotNull null
            val y=b.getOrPut(second){score(right,second)}
            if(y>second.length*.94) return@mapNotNull null
            val total=x+y
            if(total>(first.length+second.length)*.74) null else "$first $second" to total
        }.sortedBy { it.second }.take(2).map { it.first }
    }
}
