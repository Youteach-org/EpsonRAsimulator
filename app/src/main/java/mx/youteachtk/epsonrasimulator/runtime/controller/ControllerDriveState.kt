package mx.youteachtk.epsonrasimulator.runtime.controller

/** Simulated controller state, separate from physical brakes/torque or safety certification.
 * Not exposed through native commands until all transition effects are integrated.
 */
enum class ControllerPowerMode { LOW, HIGH }

data class ControllerDriveState(
    val motorsOn: Boolean = false,
    val powerMode: ControllerPowerMode = ControllerPowerMode.LOW
) {
    val motionEnabled: Boolean get() = motorsOn
    val requiresLowPowerLimits: Boolean get() = powerMode == ControllerPowerMode.LOW
}

sealed interface ControllerDriveChange {
    data object MotorOn : ControllerDriveChange
    data object MotorOff : ControllerDriveChange
    data class SetPower(val mode: ControllerPowerMode) : ControllerDriveChange
}

/** Required owner-side effects, not evidence those effects have been applied.
 * Motor On resets all documented motion settings, including CP Off; Low needs
 * actual planner limits. Motor Off requires cancellation without later replay.
 */
data class ControllerDriveTransition(
    val state: ControllerDriveState,
    val resetMotionSettings: Boolean = false,
    val enforceLowPowerLimits: Boolean = false,
    val stopMotion: Boolean = false
)

object ControllerDriveTransitions {
    /** Pure transition only. The runtime owner must check collisions/ownership
     * and apply every required effect before accepting a controller command.
     * No Reset, Forced, SFree/SLock, brake, torque or mid-move policy is modeled.
     */
    fun apply(current: ControllerDriveState, change: ControllerDriveChange): ControllerDriveTransition =
        when (change) {
            ControllerDriveChange.MotorOn -> ControllerDriveTransition(
                current.copy(motorsOn = true, powerMode = ControllerPowerMode.LOW),
                resetMotionSettings = true, enforceLowPowerLimits = true)
            ControllerDriveChange.MotorOff -> ControllerDriveTransition(
                current.copy(motorsOn = false), stopMotion = true)
            is ControllerDriveChange.SetPower -> ControllerDriveTransition(
                current.copy(powerMode = change.mode),
                enforceLowPowerLimits = change.mode == ControllerPowerMode.LOW)
        }
}
