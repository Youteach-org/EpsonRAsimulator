package mx.youteachtk.epsonrasimulator.ui

import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.Float4
import dev.romainguy.kotlin.math.Mat4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenPlanePanTest {
    @Test fun overheadViewPansInBothScreenDirectionsWithoutChangingHeight() {
        val pan = ScreenPlanePan()
        val topView = Mat4().apply {
            x = Float4(1f, 0f, 0f,0f)
            y = Float4(0f, 0f, -1f,0f)
        }
        pan.begin(100, 100, topView, 2f, 1000)
        pan.update(200, 150)
        assertTrue(pan.offset.x < 0f)
        assertEquals(0f, pan.offset.y, 0f)
        assertTrue(pan.offset.z > 0f)
        assertEquals(-pan.offset.x / 2f, pan.offset.z, 0.000001f)
    }

    @Test fun panScalesWithZoomAndRetainsSmallMovements() {
        val near = ScreenPlanePan()
        val far = ScreenPlanePan()
        near.begin(0, 0, Mat4(), 0.05f, 1000)
        far.begin(0, 0, Mat4(), 2f, 1000)
        repeat(100) { near.update(it + 1, 0) }
        far.update(100, 0)
        assertTrue(near.offset.x < 0f)
        assertEquals(far.offset.x * 0.025f, near.offset.x, 0.000001f)
    }

    @Test fun secondGestureKeepsTranslationAndUsesNewCameraAxes() {
        val pan = ScreenPlanePan()
        pan.begin(0, 0, Mat4(), 1f, 1000)
        pan.update(100, 0)
        val firstX = pan.offset.x
        val sideView = Mat4().apply { x = Float4(0f, 0f, 1f,0f) }
        pan.begin(500, 500, sideView, 1f, 1000)
        pan.update(500, 500)
        assertEquals(firstX, pan.offset.x, 0f)
        pan.update(600, 500)
        assertEquals(firstX, pan.offset.x, 0f)
        assertEquals(firstX, pan.offset.z, 0.000001f)
    }

    @Test fun missingViewportDoesNotProduceInvalidTranslation() {
        val pan = ScreenPlanePan()
        pan.begin(0, 0, Mat4(), 1f, 0)
        pan.update(100, 100)
        assertEquals(Float3(0f), pan.offset)
    }
}
