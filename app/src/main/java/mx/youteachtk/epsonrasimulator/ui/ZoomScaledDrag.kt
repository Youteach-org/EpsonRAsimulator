package mx.youteachtk.epsonrasimulator.ui

import kotlin.math.roundToInt

/** Retains subpixel motion so slow close-up gestures do not get rounded away. */
internal class ZoomScaledDrag {
    private var lastX=0
    private var lastY=0
    private var virtualX=0.0
    private var virtualY=0.0
    private var scale=1.0

    fun begin(x: Int,y: Int,distanceRatio: Float) {
        lastX=x;lastY=y;virtualX=x.toDouble();virtualY=y.toDouble()
        scale=distanceRatio.toDouble().coerceIn(0.025,1.0)
    }

    fun update(x: Int,y: Int): Pair<Int,Int> {
        virtualX+=(x-lastX)*scale;virtualY+=(y-lastY)*scale
        lastX=x;lastY=y
        return virtualX.roundToInt() to virtualY.roundToInt()
    }
}
