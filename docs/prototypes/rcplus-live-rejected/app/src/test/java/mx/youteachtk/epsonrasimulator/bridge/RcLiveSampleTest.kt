package mx.youteachtk.epsonrasimulator.bridge

import org.junit.Assert.*
import org.junit.Test

class RcLiveSampleTest {
    private fun packet(joints:String="0,1,2,3,4,5",age:String="0",board:String="10,20,30,0,90,0,100,50,2") =
        "RA1|0123456789abcdef0123456789abcdef|1|$age|PruebaEmotions|C4-A601S|$joints|$board|"
    @Test fun readsSixJointsAndBoardDimensions() {
        val sample=RcLiveSample.parse(packet())
        assertEquals(listOf(0.0,1.0,2.0,3.0,4.0,5.0),sample.joints)
        assertEquals(100.0,sample.board!![6],0.0)
    }
    @Test fun rejectsStaleNonfiniteAndMalformedSamples() {
        for(text in listOf(packet(age="2001"),packet(joints="0,0,0,0,NaN,0"),packet(joints="1,2"),packet(board="0,0,0,0,0,0,-1,1,1"),"x".repeat(16385))) {
            assertThrows(IllegalArgumentException::class.java) {RcLiveSample.parse(text)}
        }
    }
    @Test fun missingBoardIsExplicitRatherThanAnOriginPose() {
        val sample=RcLiveSample.parse(packet(board="-")+"Pizarron%20no%20disponible")
        assertNull(sample.board)
        assertEquals("Pizarron no disponible",sample.boardError)
    }
    @Test fun rejectsDuplicateSequenceButAllowsANewSession() {
        val sample=RcLiveSample.parse(packet())
        val gate=RcLiveSequence()
        assertTrue(gate.accept(sample));assertFalse(gate.accept(sample))
        assertTrue(gate.accept(sample.copy(epoch="a".repeat(32))))
    }
}
