package mx.youteachtk.epsonrasimulator.runtime.motion

import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.*
import org.junit.Test

class MotionTimingQuantizationTest {
    @Test fun unequalChordsHaveBoundedExtraTimeAndConservativeSpeedsButMayChangeVelocityAtKnots() {
        val profile=ScalarMotionProfile.plan(30.0,100.0,100.0,100.0)
        val fractions=(0..6).map {it/6.0}
        val slices=fractions.zipWithNext().map {(a,b)->MotionProfileSlice(profile,a,b)}
        var exactTotal=0.0
        for((index,slice) in slices.withIndex()) {
            val exact=profile.continuousMillisAtFraction(fractions[index+1])-profile.continuousMillisAtFraction(fractions[index])
            val extra=slice.durationMillis.toDouble()-exact
            assertTrue(extra>=0.0 && extra<1.0)
            exactTotal+=exact
        }
        val roundedTotal=slices.sumOf {it.durationMillis}
        assertEquals(1096.0,exactTotal,1e-9)
        assertEquals(1100L,roundedTotal)
        assertTrue(roundedTotal-exactTotal<slices.size)
        val sampleFraction=1e-6
        val left=5.0*(slices[0].progress(1.0)-slices[0].progress(1.0-sampleFraction))*1000/(slices[0].durationMillis*sampleFraction)
        val right=5.0*(slices[1].progress(sampleFraction)-slices[1].progress(0.0))*1000/(slices[1].durationMillis*sampleFraction)
        // The discontinuity is an acknowledged clock approximation, not a finite
        // acceleration guarantee. A future shared clock may reduce it to zero.
        assertTrue(abs(left-right)<0.17)
        assertTrue(left>31.0 && right>31.0)
        val globalClockScale=(2.0*sqrt(0.3))/1.096
        val referencePeak=sqrt(3000.0)*globalClockScale
        for(slice in slices) for(i in 0 until 100) {
            val velocity=5.0*(slice.progress((i+1)/100.0)-slice.progress(i/100.0))*100000/slice.durationMillis
            assertTrue("velocity=$velocity",velocity<=referencePeak+1e-8)
        }
        println("PROFILE_QUANTIZATION durationMs=$roundedTotal exactMs=$exactTotal boundaryLeftMmS=$left boundaryRightMmS=$right")
    }
}
