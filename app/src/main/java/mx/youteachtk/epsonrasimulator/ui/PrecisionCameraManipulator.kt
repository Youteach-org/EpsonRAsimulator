package mx.youteachtk.epsonrasimulator.ui

import io.github.sceneview.gesture.CameraGestureDetector.DefaultCameraManipulator
import io.github.sceneview.math.Position
import kotlin.math.sqrt

internal class PrecisionCameraManipulator(eye: Position,target: Position): DefaultCameraManipulator(eye,target) {
    private val homeDistance=sqrt((eye.x-target.x)*(eye.x-target.x)+(eye.y-target.y)*(eye.y-target.y)+(eye.z-target.z)*(eye.z-target.z))
    private val drag=ZoomScaledDrag()
    private val currentEye=FloatArray(3)
    private val currentTarget=FloatArray(3)
    private val currentUp=FloatArray(3)

    init {minZoomDistanceFactor=0.025f}

    override fun grabBegin(x: Int,y: Int,strafe: Boolean) {
        manipulator.getLookAt(currentEye,currentTarget,currentUp)
        val distance=sqrt((0..2).sumOf {val d=(currentEye[it]-currentTarget[it]).toDouble();d*d}).toFloat()
        drag.begin(x,y,distance/homeDistance)
        super.grabBegin(x,y,strafe)
    }

    override fun grabUpdate(x: Int,y: Int) {
        val (scaledX,scaledY)=drag.update(x,y)
        super.grabUpdate(scaledX,scaledY)
    }
}
