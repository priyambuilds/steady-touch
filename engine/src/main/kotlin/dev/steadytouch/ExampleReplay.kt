package dev.steadytouch

/** Fictional examples through the bundled live path. No editor, profile or saved phrases. */
enum class ExampleReplay(val heading:String,val input:String,val caption:String){
    REPEAT("Extra taps","meeet me","The last e arrives just after the second. Watch what happens to the double letter."),
    CONTEXT("A later clue","the worl is here.\nsee it.\nopen the atlas","The last line gives the keyboard a clue about the first word."),
    CONTROL("Intentional doubles","coffee book meeting","A steady double letter can be intentional. Compare the two lines.");
    fun run(words:Words):ResultLine{
        var down=0L
        val events=input.mapIndexed{i,c->
            down+=if(this==REPEAT && i==3)65L else 176L
            Contact(c,centers[c]?.let{Tap(c,down,down+55,List(3){_->it})})
        }
        return replayContacts(events,starter,Options(),words,unified=true)
    }
}
