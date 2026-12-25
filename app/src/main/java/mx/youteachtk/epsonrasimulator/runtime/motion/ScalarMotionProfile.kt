package mx.youteachtk.epsonrasimulator.runtime.motion

import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * Rest-to-rest scalar path timing, independent of geometry and controller state.
 * Distances, speeds and accelerations must use consistent units (mm or degrees).
 * Millisecond rounding stretches the whole profile, so it never raises its limits.
 */
class ScalarMotionProfile private constructor(
    private val distance: Double,
    private val peakSpeed: Double,
    private val acceleration: Double?,
    private val deceleration: Double?,
    private val accelerationSeconds: Double,
    private val cruiseSeconds: Double,
    private val accelerationDistance: Double,
    private val decelerationDistance: Double,
    private val totalSeconds: Double,
    val durationMillis: Long
) {
    /** Upper bound on normalized path speed, including conservative clock rounding. */
    val maximumFractionPerSecond: Double
        get() = if (distance == 0.0) 0.0 else
            peakSpeed / distance * (totalSeconds / (durationMillis.toDouble() / 1000.0))

    fun fractionAt(elapsedMillis: Long): Double = fractionAtMillis(elapsedMillis.toDouble())

    fun fractionAtMillis(elapsedMillis: Double): Double {
        require(elapsedMillis.isFinite() && elapsedMillis >= 0.0) { "Elapsed time must be non-negative" }
        if (elapsedMillis >= durationMillis) return 1.0
        if (elapsedMillis == 0.0) return 0.0
        val seconds = elapsedMillis.toDouble() / durationMillis.toDouble() * totalSeconds
        val position = when {
            acceleration == null -> distance * elapsedMillis.toDouble() / durationMillis.toDouble()
            seconds < accelerationSeconds -> (acceleration * seconds) * seconds / 2.0
            seconds < accelerationSeconds + cruiseSeconds ->
                accelerationDistance + peakSpeed * (seconds - accelerationSeconds)
            else -> {
                val remaining = totalSeconds - seconds
                distance - (requireNotNull(deceleration) * remaining) * remaining / 2.0
            }
        }
        return (position / distance).coerceIn(0.0, 1.0)
    }

    /** Continuous inverse used for slices; no extra rounding at internal path knots. */
    fun continuousMillisAtFraction(fraction: Double): Double {
        require(fraction.isFinite() && fraction in 0.0..1.0)
        if (fraction == 0.0 || durationMillis == 0L) return 0.0
        if (fraction == 1.0) return durationMillis.toDouble()
        val position = fraction * distance
        val seconds = when {
            acceleration == null -> fraction * totalSeconds
            position < accelerationDistance -> sqrt(position / acceleration) * sqrt(2.0)
            position <= distance - decelerationDistance -> accelerationSeconds + (position - accelerationDistance) / peakSpeed
            else -> totalSeconds - sqrt((distance - position) / requireNotNull(deceleration)) * sqrt(2.0)
        }
        return (seconds / totalSeconds * durationMillis.toDouble()).coerceIn(0.0, durationMillis.toDouble())
    }

    /** First whole millisecond at or after a path fraction on the global profile. */
    fun timeAtFraction(fraction: Double): Long {
        require(fraction.isFinite() && fraction in 0.0..1.0) { "Path fraction outside 0..1" }
        if (fraction == 0.0 || durationMillis == 0L) return 0
        if (fraction == 1.0) return durationMillis
        // Invert on the actual rounded clock rather than rounding an analytic
        // square root a second time (which can move an exact 500 ms to 501 ms).
        // Monotonic bisection is bounded by 63 steps for every valid Long clock.
        var before = 0L
        var atOrAfter = durationMillis
        while (atOrAfter - before > 1L) {
            val middle = before + (atOrAfter - before) / 2L
            if (fractionAt(middle) >= fraction) atOrAfter = middle else before = middle
        }
        return atOrAfter
    }

    /** Stretch every phase together; used when a joint speed limit requires a slower path. */
    fun stretchedTo(newDurationMillis: Long): ScalarMotionProfile {
        require(newDurationMillis >= durationMillis) { "A profile may only be slowed down" }
        require(distance != 0.0 || newDurationMillis == 0L) { "A zero path has no timed phases" }
        return ScalarMotionProfile(distance, peakSpeed, acceleration, deceleration,
            accelerationSeconds, cruiseSeconds, accelerationDistance, decelerationDistance,
            totalSeconds, newDurationMillis)
    }

    companion object {
        fun plan(
            distance: Double,
            maxSpeed: Double,
            acceleration: Double?,
            deceleration: Double?
        ): ScalarMotionProfile {
            require(distance.isFinite() && distance >= 0.0) { "Distance must be finite and non-negative" }
            require(maxSpeed.isFinite() && maxSpeed > 0.0) { "Speed must be finite and positive" }
            require((acceleration == null) == (deceleration == null)) { "Specify both acceleration and deceleration" }
            for (limit in listOfNotNull(acceleration, deceleration)) {
                require(limit.isFinite() && limit > 0.0) { "Acceleration must be finite and positive" }
            }
            if (distance == 0.0) return ScalarMotionProfile(0.0, 0.0, acceleration, deceleration,
                0.0, 0.0, 0.0, 0.0, 0.0, 0)
            if (acceleration == null) {
                val seconds = distance / maxSpeed
                return ScalarMotionProfile(distance, maxSpeed, null, null, 0.0, seconds,
                    0.0, 0.0, seconds, roundedDuration(seconds))
            }
            val decel = requireNotNull(deceleration)
            // This reciprocal sum form avoids overflow in acceleration * deceleration.
            val combined = if (acceleration <= decel) acceleration / (1.0 + acceleration / decel)
                else decel / (1.0 + decel / acceleration)
            val triangularPeak = sqrt(distance) * sqrt(combined) * sqrt(2.0)
            require(triangularPeak.isFinite() && triangularPeak > 0.0) { "Motion limits exceed numeric range" }
            val peak = minOf(maxSpeed, triangularPeak)
            val accelerateTime = peak / acceleration
            val decelerateTime = peak / decel
            val accelerateDistance = peak * accelerateTime / 2.0
            val decelerateDistance = peak * decelerateTime / 2.0
            val cruiseTime = if (triangularPeak <= maxSpeed) 0.0 else
                ((distance - accelerateDistance - decelerateDistance) / peak).coerceAtLeast(0.0)
            val seconds = accelerateTime + cruiseTime + decelerateTime
            require(listOf(accelerateTime, decelerateTime, accelerateDistance, decelerateDistance, cruiseTime).all { it.isFinite() }) {
                "Motion phases exceed numeric range"
            }
            return ScalarMotionProfile(distance, peak, acceleration, decel, accelerateTime,
                cruiseTime, accelerateDistance, decelerateDistance, seconds, roundedDuration(seconds))
        }

        private fun roundedDuration(seconds: Double): Long {
            val millis = seconds * 1000.0
            require(millis.isFinite() && millis > 0.0 && millis < Long.MAX_VALUE.toDouble()) {
                "Motion duration exceeds clock range"
            }
            return ceil(millis).toLong().coerceAtLeast(1)
        }
    }
}
