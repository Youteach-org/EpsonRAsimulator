package mx.youteachtk.epsonrasimulator.runtime.controller

import org.junit.Assert.*
import org.junit.Test

class ControllerDriveStateTest {
    @Test fun startupCannotMoveAndRequiresLowPowerLimits() {
        val state = ControllerDriveState()
        assertFalse(state.motionEnabled)
        assertEquals(ControllerPowerMode.LOW, state.powerMode)
        assertTrue(state.requiresLowPowerLimits)
    }

    @Test fun motorOnAlwaysResetsMotionSettingsAndReturnsToLowPower() {
        val high = ControllerDriveState(motorsOn = true, powerMode = ControllerPowerMode.HIGH)
        val result = ControllerDriveTransitions.apply(high, ControllerDriveChange.MotorOn)
        assertTrue(result.state.motionEnabled)
        assertEquals(ControllerPowerMode.LOW, result.state.powerMode)
        assertTrue(result.resetMotionSettings)
        assertTrue(result.enforceLowPowerLimits)
        assertFalse(result.stopMotion)
        val repeated = ControllerDriveTransitions.apply(result.state, ControllerDriveChange.MotorOn)
        assertTrue(repeated.resetMotionSettings)
        assertEquals(result.state, repeated.state)
    }

    @Test fun motorOffDisablesMotionAndRequestsCancellation() {
        val high = ControllerDriveState(motorsOn = true, powerMode = ControllerPowerMode.HIGH)
        val result = ControllerDriveTransitions.apply(high, ControllerDriveChange.MotorOff)
        assertFalse(result.state.motionEnabled)
        assertTrue(result.stopMotion)
        assertFalse(result.resetMotionSettings)
        // Off does not invent an undocumented power-mode change. Next On forces Low.
        assertEquals(ControllerPowerMode.HIGH, result.state.powerMode)
    }

    @Test fun powerModeNeverEnablesMotorsAndLowRequiresPlannerLimits() {
        val high = ControllerDriveTransitions.apply(ControllerDriveState(),
            ControllerDriveChange.SetPower(ControllerPowerMode.HIGH))
        assertFalse(high.state.motionEnabled)
        assertFalse(high.state.requiresLowPowerLimits)
        assertFalse(high.resetMotionSettings)
        assertFalse(high.enforceLowPowerLimits)
        val low = ControllerDriveTransitions.apply(high.state,
            ControllerDriveChange.SetPower(ControllerPowerMode.LOW))
        assertFalse(low.state.motionEnabled)
        assertTrue(low.enforceLowPowerLimits)
        assertTrue(low.state.requiresLowPowerLimits)
        assertFalse(low.stopMotion)
    }
}
