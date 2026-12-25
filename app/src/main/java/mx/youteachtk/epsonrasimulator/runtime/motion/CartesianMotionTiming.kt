package mx.youteachtk.epsonrasimulator.runtime.motion

/**
 * Timing selection for a Cartesian Move, using one profile over all IK samples.
 * Epson Move ROT selects SpeedR/AccelR and ignores SpeedS/AccelS. Without ROT the
 * translation limits apply. This does not implement CP blending or Accel percent.
 * Geometry, joint-limit validation and collision checks remain the caller's job.
 */
object CartesianMotionTiming {
    fun plan(
        distanceMm: Double,
        rotationDegrees: Double,
        linearSpeed: Double,
        linearAcceleration: Double?,
        linearDeceleration: Double?,
        rotationSpeed: Double,
        rotationAcceleration: Double?,
        rotationDeceleration: Double?,
        rot: Boolean
    ): ScalarMotionProfile {
        require(distanceMm.isFinite() && distanceMm >= 0.0) { "Cartesian distance must be finite and non-negative" }
        require(rotationDegrees.isFinite() && rotationDegrees >= 0.0) { "Rotation must be finite and non-negative" }
        return if (rot) {
            require(rotationDegrees > 0.0 || distanceMm == 0.0) { "Move ROT requires an orientation change" }
            ScalarMotionProfile.plan(rotationDegrees, rotationSpeed, rotationAcceleration, rotationDeceleration)
        } else {
            require(distanceMm > 0.0 || rotationDegrees == 0.0) { "Orientation-only Move requires ROT" }
            ScalarMotionProfile.plan(distanceMm, linearSpeed, linearAcceleration, linearDeceleration)
        }
    }
}
