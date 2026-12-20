package dev.steadytouch
import kotlin.test.*
import kotlin.random.Random

class FlowReleaseTest {
    @Test fun cancellationAndSuffix(){
        val random=Random(501)
        repeat(1200){
            val before="the boook "
            val proposal=PauseRepair("the book ",emptySet(),1,2)
            val suffix=CharArray(random.nextInt(1,32)){('a'..'z').random(random)}.concatToString()
            val current=before+suffix
            assertEquals(proposal.text+suffix,AppendReview.merge(before,current,proposal)?.text)
            assertNull(AppendReview.merge(before,current.replaceFirst("the","her"),proposal))
            assertNull(AppendReview.merge(before,current+"\n\nnext",proposal))
            val epoch=ReviewEpoch()
            val token=epoch.ticket()
            epoch.cancel()
            assertFalse(epoch.valid(token))
        }
    }
    @Test fun protected(){
        for(w in "never not cannot pay stop cancel million seven".split(' ')){
            assertFalse(ReviewSafety.allows("please $w now","please go now",emptySet()))
        }
        assertFalse(ReviewSafety.allows("go now\n\nhello","go then\n\nhello",emptySet()))
    }
}
