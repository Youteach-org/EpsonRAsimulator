package mx.youteachtk.epsonrasimulator.runtime.motion

import org.junit.Assert.*
import org.junit.Test

class CartesianMotionTimingTest {
    @Test fun linearModeUsesMmProfileAndRotationModeUsesAngularProfile() {
        val linear=CartesianMotionTiming.plan(100.0,90.0,20.0,10.0,20.0,90.0,90.0,90.0,false)
        val rotation=CartesianMotionTiming.plan(100.0,90.0,20.0,10.0,20.0,90.0,90.0,90.0,true)
        assertEquals(6500L,linear.durationMillis)
        assertEquals(2000L,rotation.durationMillis)
        assertEquals(0.125,rotation.fractionAt(500),1e-12)
        assertEquals(5500L,linear.timeAtFraction(0.9))
    }

    @Test fun rotationOnlyRequiresRotAndTranslationOnlyRejectsRot() {
        val angular=CartesianMotionTiming.plan(0.0,90.0,20.0,10.0,20.0,90.0,90.0,90.0,true)
        assertEquals(2000L,angular.durationMillis)
        assertThrows(IllegalArgumentException::class.java) { CartesianMotionTiming.plan(0.0,90.0,20.0,10.0,20.0,90.0,90.0,90.0,false) }
        assertThrows(IllegalArgumentException::class.java) { CartesianMotionTiming.plan(100.0,0.0,20.0,10.0,20.0,90.0,90.0,90.0,true) }
        assertEquals(0L,CartesianMotionTiming.plan(0.0,0.0,20.0,10.0,20.0,90.0,90.0,90.0,false).durationMillis)
    }

    @Test fun invalidPhysicalDistancesAndLimitsFailClosed() {
        for(distance in listOf(-1.0,Double.NaN,Double.POSITIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) { CartesianMotionTiming.plan(distance,90.0,20.0,10.0,20.0,90.0,90.0,90.0,false) }
            assertThrows(IllegalArgumentException::class.java) { CartesianMotionTiming.plan(100.0,distance,20.0,10.0,20.0,90.0,90.0,90.0,true) }
        }
        assertThrows(IllegalArgumentException::class.java) { CartesianMotionTiming.plan(100.0,90.0,0.0,10.0,20.0,90.0,90.0,90.0,false) }
        assertThrows(IllegalArgumentException::class.java) { CartesianMotionTiming.plan(100.0,90.0,20.0,10.0,20.0,0.0,90.0,90.0,true) }
    }
}
