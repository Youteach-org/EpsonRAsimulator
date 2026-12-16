package mx.youteachtk.epsonrasimulator.ui

import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.Mat4
import kotlin.math.tan

/** Pan in the current camera plane, with no ray intersection against a fixed world plane. */
internal class ScreenPlanePan {
    var offset = Float3(0f)
        private set
    private var origin = Float3(0f)
    private var right = Float3(0f)
    private var up = Float3(0f)
    private var startX = 0
    private var startY = 0
    private var unitsPerPixel = 0f

    fun begin(x: Int, y: Int, camera: Mat4, distance: Float, viewportHeight: Int) {
        startX = x
        startY = y
        origin = offset
        right = Float3(camera.x.x,camera.x.y,camera.x.z)
        up = Float3(camera.y.x,camera.y.y,camera.y.z)
        // Filament's default manipulator has a vertical 33 degree field of view.
        unitsPerPixel = if (viewportHeight > 0 && distance.isFinite() && distance > 0f) {
            2f * distance * tan(Math.toRadians(33.0 / 2)).toFloat() / viewportHeight
        } else 0f
    }

    fun update(x: Int, y: Int) {
        // SceneView supplies viewport coordinates with Y pointing up. Move the camera opposite
        // the fingers so the scene follows the drag. Float motion avoids close-up quantization.
        val dx=(x-startX)*unitsPerPixel
        val dy=(y-startY)*unitsPerPixel
        offset=Float3(origin.x-right.x*dx-up.x*dy,
            origin.y-right.y*dx-up.y*dy,origin.z-right.z*dx-up.z*dy)
    }
}
