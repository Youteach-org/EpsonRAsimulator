package mx.youteachtk.epsonrasimulator.runtime.motion

import org.junit.Assert.*
import org.junit.Test

class ScalarMotionProfileTest {
    @Test fun triangularProfileStartsAndStopsAtRest() {
        val profile=ScalarMotionProfile.plan(100.0,100.0,100.0,100.0)
        assertEquals(2000L,profile.durationMillis)
        assertEquals(0.0,profile.fractionAt(0),0.0)
        assertEquals(0.125,profile.fractionAt(500),1e-12)
        assertEquals(0.5,profile.fractionAt(1000),1e-12)
        assertEquals(0.875,profile.fractionAt(1500),1e-12)
        assertEquals(1.0,profile.fractionAt(2000),0.0)
        assertEquals(500L,profile.timeAtFraction(0.125))
    }

    @Test fun asymmetricTrapezoidUsesIndependentAccelerationAndDeceleration() {
        val profile=ScalarMotionProfile.plan(100.0,20.0,10.0,20.0)
        assertEquals(6500L,profile.durationMillis)
        assertEquals(0.05,profile.fractionAt(1000),1e-12)
        assertEquals(0.2,profile.fractionAt(2000),1e-12)
        assertEquals(0.9,profile.fractionAt(5500),1e-12)
        assertEquals(0.975,profile.fractionAt(6000),1e-12)
        assertEquals(5500L,profile.timeAtFraction(0.9))
    }

    @Test fun inverseAndSamplesUseOneGlobalClockAcrossUnequalPathSegments() {
        val profile=ScalarMotionProfile.plan(100.0,100.0,100.0,100.0)
        assertEquals(listOf(0L,500L,1000L,1500L,2000L),listOf(0.0,0.125,0.5,0.875,1.0).map(profile::timeAtFraction))
        var previous=0.0
        for(t in 0L..profile.durationMillis) {
            val fraction=profile.fractionAt(t)
            assertTrue(fraction>=previous)
            assertEquals(t.toDouble(),profile.timeAtFraction(fraction).toDouble(),1.0)
            previous=fraction
        }
    }

    @Test fun conservativeMillisecondRoundingNeverSpeedsUpTheProfile() {
        val profile=ScalarMotionProfile.plan(1.0,3.0,null,null)
        assertEquals(334L,profile.durationMillis)
        assertEquals(0.5,profile.fractionAt(167),1e-12)
        assertEquals(334L,profile.timeAtFraction(1.0))
    }

    @Test fun zeroDistanceHasAnImmediateEndpoint() {
        val profile=ScalarMotionProfile.plan(0.0,10.0,10.0,10.0)
        assertEquals(0L,profile.durationMillis)
        assertEquals(1.0,profile.fractionAt(0),0.0)
        assertEquals(0L,profile.timeAtFraction(0.5))
    }

    @Test fun stretchingPreservesGlobalShapeAndLowersPeakVelocity() {
        val original=ScalarMotionProfile.plan(100.0,100.0,100.0,100.0)
        val slower=original.stretchedTo(4000)
        assertEquals(1.0,original.maximumFractionPerSecond,1e-12)
        assertEquals(0.5,slower.maximumFractionPerSecond,1e-12)
        assertEquals(0.125,slower.fractionAt(1000),1e-12)
        assertEquals(3000L,slower.timeAtFraction(0.875))
        assertEquals(2000L,original.durationMillis)
        assertThrows(IllegalArgumentException::class.java) { original.stretchedTo(1000) }
    }

    @Test fun invalidAndOverflowingInputsAreRejected() {
        for(value in listOf(Double.NaN,Double.POSITIVE_INFINITY,-1.0)) {
            assertThrows(IllegalArgumentException::class.java) { ScalarMotionProfile.plan(value,10.0,10.0,10.0) }
        }
        for(value in listOf(Double.NaN,Double.POSITIVE_INFINITY,0.0,-1.0)) {
            assertThrows(IllegalArgumentException::class.java) { ScalarMotionProfile.plan(10.0,value,10.0,10.0) }
            assertThrows(IllegalArgumentException::class.java) { ScalarMotionProfile.plan(10.0,10.0,value,10.0) }
            assertThrows(IllegalArgumentException::class.java) { ScalarMotionProfile.plan(10.0,10.0,10.0,value) }
        }
        assertThrows(IllegalArgumentException::class.java) { ScalarMotionProfile.plan(Double.MAX_VALUE,Double.MIN_VALUE,null,null) }
        assertThrows(IllegalArgumentException::class.java) { ScalarMotionProfile.plan(1.0,1.0,1.0,null) }
        val profile=ScalarMotionProfile.plan(1.0,1.0,null,null)
        for(f in listOf(-0.1,1.1,Double.NaN)) assertThrows(IllegalArgumentException::class.java) { profile.timeAtFraction(f) }
        assertThrows(IllegalArgumentException::class.java) { profile.fractionAt(-1) }
    }
}
