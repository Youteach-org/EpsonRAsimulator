package mx.youteachtk.epsonrasimulator.runtime.motion

import kotlin.math.ceil

/** A chord cut from one shared motion profile, not a new rest-to-rest move. */
class MotionProfileSlice(
    val profile: ScalarMotionProfile,
    val fromFraction: Double,
    val toFraction: Double
) {
    private val fromMillis: Double
    private val spanMillis: Double
    val durationMillis: Long
    /** Peak derivative of progress with respect to normalized local time. */
    val maximumProgressRate: Double

    init {
        require(fromFraction.isFinite() && toFraction.isFinite() && fromFraction >= 0.0 && toFraction <= 1.0 && fromFraction < toFraction)
        fromMillis = profile.continuousMillisAtFraction(fromFraction)
        spanMillis = profile.continuousMillisAtFraction(toFraction) - fromMillis
        require(spanMillis.isFinite() && spanMillis > 0.0 && spanMillis < Long.MAX_VALUE.toDouble())
        durationMillis = ceil(spanMillis).toLong().coerceAtLeast(1)
        maximumProgressRate = profile.maximumFractionPerSecond * spanMillis / 1000.0 / (toFraction - fromFraction)
        require(maximumProgressRate.isFinite() && maximumProgressRate > 0.0)
    }

    fun progress(elapsedFraction: Double): Double {
        require(elapsedFraction.isFinite() && elapsedFraction in 0.0..1.0)
        if (elapsedFraction == 0.0 || elapsedFraction == 1.0) return elapsedFraction
        val global = profile.fractionAtMillis(fromMillis + spanMillis * elapsedFraction)
        return ((global - fromFraction) / (toFraction - fromFraction)).coerceIn(0.0, 1.0)
    }
}
