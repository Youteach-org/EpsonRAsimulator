package mx.youteachtk.epsonrasimulator.ui

import io.github.sceneview.gesture.CameraGestureDetector.DefaultCameraManipulator
import io.github.sceneview.math.Position
import dev.romainguy.kotlin.math.Mat4
import dev.romainguy.kotlin.math.Float4
import kotlin.math.sqrt

internal class PrecisionCameraManipulator(eye: Position,target: Position): DefaultCameraManipulator(eye,target) {
    private val pivot = Position(target.x, target.y, target.z)
    private val homeDistance=sqrt((eye.x-target.x)*(eye.x-target.x)+(eye.y-target.y)*(eye.y-target.y)+(eye.z-target.z)*(eye.z-target.z))
    private val drag=ZoomScaledDrag()
    private val currentEye=FloatArray(3)
    private val currentTarget=FloatArray(3)
    private val currentUp=FloatArray(3)
    private val pan = ScreenPlanePan()
    private var panning = false
    private var viewportHeight = 0

    init {minZoomDistanceFactor=0.025f}

    override fun setViewport(width: Int, height: Int) {
        viewportHeight = height
        super.setViewport(width, height)
    }

    override fun getTransform(): Mat4 {
        // SceneView caches this matrix: never mutate it or pan accumulates every frame.
        val base=super.getTransform()
        return Mat4(base.x,base.y,base.z,Float4(base.w.x+pan.offset.x,
            base.w.y+pan.offset.y,base.w.z+pan.offset.z,base.w.w))
    }

    override fun grabBegin(x: Int,y: Int,strafe: Boolean) {
        manipulator.getLookAt(currentEye,currentTarget,currentUp)
        // getLookAt's target becomes a unit-length gaze point after orbiting, not the pivot.
        // Native panning is bypassed, so its pivot remains the original target.
        val dx=currentEye[0]-pivot.x
        val dy=currentEye[1]-pivot.y
        val dz=currentEye[2]-pivot.z
        val distance=sqrt(dx*dx+dy*dy+dz*dz)
        panning = strafe
        if (strafe) {
            super.grabEnd()
            pan.begin(x, y, super.getTransform(), distance, viewportHeight)
            return
        }
        drag.begin(x,y,distance/homeDistance)
        super.grabBegin(x,y,strafe)
    }

    override fun grabUpdate(x: Int,y: Int) {
        if (panning) {
            pan.update(x, y)
            return
        }
        val (scaledX,scaledY)=drag.update(x,y)
        super.grabUpdate(scaledX,scaledY)
    }

    override fun grabEnd() {
        panning = false
        super.grabEnd()
    }
}
