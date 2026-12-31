package mx.youteachtk.epsonrasimulator.runtime.motion

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.kinematics.Matrix4
import mx.youteachtk.epsonrasimulator.kinematics.SimulationPoseTransforms
import mx.youteachtk.epsonrasimulator.kinematics.Vector3
import mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionEnvironment
import mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionPoint
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointExpression
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointDefinition
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/** Pure Local administration and the two documented point-calibration methods. */
object LocalFrameOperations {
    enum class PairAlignment { MIDPOINT, LEFT, RIGHT }
    enum class AxisAlignment { X, Y }

    /** Native numeric Local selectors truncate before checking the 1..15 range. */
    fun checkedIndex(value: Double): Int {
        require(value.isFinite()) { "Local number must be finite" }
        return value.toInt().also(::requireIndex)
    }

    fun point(environment: TaskMotionEnvironment, index: Int): TaskMotionPoint {
        requireIndex(index)
        val transform = requireNotNull(environment.locals[index]) { "Undefined Local $index" }
        return environment.localDefinitions[index] ?: framePoint(transform)
    }

    fun define(environment: TaskMotionEnvironment, index: Int, transform: Matrix4,
               uOffset: Double? = null): TaskMotionEnvironment {
        requireIndex(index)
        val definition = framePoint(transform)
        return store(environment, index, transform, definition, uOffset)
    }

    fun define(environment: TaskMotionEnvironment, index: Int, definition: TaskMotionPoint,
               uOffset: Double? = null): TaskMotionEnvironment {
        requireIndex(index)
        require(definition.coordinatesDefined) { "Point coordinates are undefined" }
        require(definition.local in 0..15) { "Invalid Local point metadata" }
        TaskPointExpression.fromCoordinates(TaskPointExpression.coordinates(definition.pose))
        val transform = SimulationPoseTransforms.fromPose(definition.pose)
        return store(environment, index, transform,
            definition.copy(label = "", configuration = TaskPointConfiguration.NATIVE_XY, undefinedMask = 0), uOffset)
    }

    fun clear(environment: TaskMotionEnvironment, index: Int): TaskMotionEnvironment {
        requireIndex(index)
        return environment.copy(
            locals = environment.locals - index,
            localDefinitions = environment.localDefinitions - index,
            localUOffsets = environment.localUOffsets - index
        )
    }

    /** BaseU has an independent, arithmetic U correction; it does not change Local(n). */
    fun uOffsetFromPairs(local1: CartesianPose, base1: CartesianPose,
                         local2: CartesianPose, base2: CartesianPose,
                         alignment: PairAlignment = PairAlignment.MIDPOINT): Double {
        require(listOf(local1, base1, local2, base2).all { it.rz.isFinite() && abs(it.rz) <= 360.0 }) {
            "Local calibration U coordinates outside supported range"
        }
        val first = base1.rz - local1.rz
        val second = base2.rz - local2.rz
        return when (alignment) {
            PairAlignment.MIDPOINT -> (first + second) * 0.5
            PairAlignment.LEFT -> first
            PairAlignment.RIGHT -> second
        }
    }

    fun toBase(environment: TaskMotionEnvironment, point: TaskMotionPoint): CartesianPose {
        require(point.coordinatesDefined) { "Point coordinates are undefined" }
        val frame = conversionFrame(environment, point.local)
        TaskPointExpression.fromCoordinates(TaskPointExpression.coordinates(point.pose))
        if (point.local == 0) return point.pose
        val physical = SimulationPoseTransforms.toPose(frame * SimulationPoseTransforms.fromPose(point.pose))
        return correctedPlanarOrientation(environment, point.pose, point.local, physical, inverse = false)
    }

    /** Dist uses position only, so missing orientation does not prevent the conversion. */
    fun positionInBase(environment: TaskMotionEnvironment, point: TaskMotionPoint): Vector3 {
        require(point.undefinedMask and TaskPointDefinition.POSITION == 0) { "Point position is undefined" }
        return conversionFrame(environment, point.local).transformPoint(position(point.pose))
    }

    fun fromBase(environment: TaskMotionEnvironment, pose: CartesianPose, local: Int): CartesianPose {
        val frame = conversionFrame(environment, local)
        TaskPointExpression.fromCoordinates(TaskPointExpression.coordinates(pose))
        if (local == 0) return pose
        val relative = SimulationPoseTransforms.toPose(frame.inverseRigid() * SimulationPoseTransforms.fromPose(pose))
        return correctedPlanarOrientation(environment, pose, local, relative, inverse = true)
    }

    /**
     * Pair calibration rotates in XY without scaling. Unequal point distances use
     * their midpoints unless L/R selects the first/second pair, including Z.
     */
    fun fromPairs(local1: CartesianPose, base1: CartesianPose,
                  local2: CartesianPose, base2: CartesianPose,
                  alignment: PairAlignment = PairAlignment.MIDPOINT): Matrix4 {
        val a = position(local1)
        val b = position(base1)
        val c = position(local2)
        val d = position(base2)
        val localDirection = c - a
        val baseDirection = d - b
        require(hypot(localDirection.x, localDirection.y) > 1e-10 &&
            hypot(baseDirection.x, baseDirection.y) > 1e-10) { "Local calibration needs two distinct XY points in each frame" }
        val angle = Math.toDegrees(atan2(baseDirection.y, baseDirection.x) -
            atan2(localDirection.y, localDirection.x))
        val rotation = Matrix4.rotation(Vector3.Z, angle)
        val (localAnchor, baseAnchor) = when (alignment) {
            PairAlignment.MIDPOINT -> (a + c) * 0.5 to (b + d) * 0.5
            PairAlignment.LEFT -> a to b
            PairAlignment.RIGHT -> c to d
        }
        val translation = baseAnchor - rotation.transformPoint(localAnchor)
        return validated(Matrix4.translation(translation) * rotation)
    }

    /** XYZ only; the selected axis is exact and the other is projected onto its perpendicular plane. */
    fun fromAxes(origin: CartesianPose, xAxis: CartesianPose, yAxis: CartesianPose,
                 alignment: AxisAlignment = AxisAlignment.X): Matrix4 {
        val translation = position(origin)
        val xDirection = unit(position(xAxis) - translation)
        val yDirection = unit(position(yAxis) - translation)
        val z = unit(cross(xDirection, yDirection))
        val x: Vector3
        val y: Vector3
        when (alignment) {
            AxisAlignment.X -> {
                x = xDirection
                y = unit(cross(z, x))
            }
            AxisAlignment.Y -> {
                y = yDirection
                x = unit(cross(y, z))
            }
        }
        val cosPitch = hypot(x.x, x.y)
        val pitch = atan2(-x.z, cosPitch)
        val roll = if (cosPitch > 1e-10) atan2(y.z, z.z) else 0.0
        val yaw = if (cosPitch > 1e-10) atan2(x.y, x.x) else atan2(-y.x, y.y)
        return validated(SimulationPoseTransforms.fromPose(CartesianPose(
            translation.x, translation.y, translation.z,
            Math.toDegrees(roll), Math.toDegrees(pitch), Math.toDegrees(yaw)
        )))
    }

    private fun requireIndex(index: Int) {
        require(index in 1..15) { "Local number must be in 1..15" }
    }

    private fun store(environment: TaskMotionEnvironment, index: Int, transform: Matrix4,
                      definition: TaskMotionPoint, uOffset: Double?): TaskMotionEnvironment {
        require(uOffset == null || uOffset.isFinite()) { "Local U correction must be finite" }
        return environment.copy(
            locals = environment.locals + (index to transform),
            localDefinitions = environment.localDefinitions + (index to definition),
            localUOffsets = if (uOffset == null) environment.localUOffsets - index
                else environment.localUOffsets + (index to uOffset)
        )
    }

    private fun conversionFrame(environment: TaskMotionEnvironment, local: Int): Matrix4 {
        require(local in 0..15) { "Local number must be in 0..15 for conversion" }
        return requireNotNull(environment.locals[local]) { "Undefined Local $local" }
    }

    private fun correctedPlanarOrientation(environment: TaskMotionEnvironment, original: CartesianPose,
                                            local: Int, transformed: CartesianPose, inverse: Boolean): CartesianPose {
        val offset = environment.localUOffsets[local]
        val result = if (offset != null && original.ry == 0.0 && original.rx == 0.0) {
            require(offset.isFinite()) { "Local U correction must be finite" }
            // Native BaseU applies only to planar input and preserves the raw U sum.
            transformed.copy(rx = 0.0, ry = 0.0, rz = original.rz + if (inverse) -offset else offset)
        } else transformed
        return TaskPointExpression.fromCoordinates(TaskPointExpression.coordinates(result))
    }

    private fun framePoint(transform: Matrix4): TaskMotionPoint {
        val pose = SimulationPoseTransforms.toPose(transform)
        TaskPointExpression.fromCoordinates(TaskPointExpression.coordinates(pose))
        return TaskMotionPoint(pose, configuration = TaskPointConfiguration.NATIVE_XY, undefinedMask = 0)
    }

    private fun validated(transform: Matrix4): Matrix4 = transform.also { framePoint(it) }

    private fun position(pose: CartesianPose): Vector3 {
        require(listOf(pose.x, pose.y, pose.z).all { it.isFinite() && abs(it) <= 2000.0 }) {
            "Local calibration point coordinates outside supported range"
        }
        return Vector3(pose.x, pose.y, pose.z)
    }

    private fun unit(vector: Vector3): Vector3 {
        require(vector.length.isFinite() && vector.length > 1e-10) { "Local calibration axes must be distinct and noncollinear" }
        return vector.normalized()
    }

    private fun cross(a: Vector3, b: Vector3) = Vector3(
        a.y * b.z - a.z * b.y,
        a.z * b.x - a.x * b.z,
        a.x * b.y - a.y * b.x
    )
}
