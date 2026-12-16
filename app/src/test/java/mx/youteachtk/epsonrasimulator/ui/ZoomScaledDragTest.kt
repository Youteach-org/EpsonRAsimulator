package mx.youteachtk.epsonrasimulator.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ZoomScaledDragTest {
    @Test fun closeViewReducesBothDirectionsAndPreservesSlowMotion() {
        val drag=ZoomScaledDrag()
        drag.begin(100,100,0.1f)
        repeat(100) {drag.update(101+it,99-it)}
        assertEquals(110 to 90,drag.update(200,0))
    }
    @Test fun newGestureResetsOriginAndDistantViewKeepsNormalSpeed() {
        val drag=ZoomScaledDrag()
        drag.begin(100,100,0.025f)
        assertEquals(101 to 99,drag.update(140,60))
        drag.begin(400,300,2f)
        assertEquals(420 to 270,drag.update(420,270))
    }
}
