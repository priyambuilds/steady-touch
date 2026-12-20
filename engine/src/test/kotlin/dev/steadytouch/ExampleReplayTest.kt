package dev.steadytouch

import kotlin.test.*

class ExampleReplayTest {
    @Test fun offlineExamples(){
        val words=LiveSessionTest.dictionary
        repeat(2){
            assertEquals("meet me",ExampleReplay.REPEAT.run(words).output)
            assertEquals("the world is here.\nsee it.\nopen the atlas",ExampleReplay.CONTEXT.run(words).output)
            assertEquals("coffee book meeting",ExampleReplay.CONTROL.run(words).output)
        }
    }
}
