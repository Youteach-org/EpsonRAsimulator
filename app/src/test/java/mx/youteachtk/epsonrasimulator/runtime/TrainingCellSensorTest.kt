package mx.youteachtk.epsonrasimulator.runtime

import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import mx.youteachtk.epsonrasimulator.runtime.training.*
import mx.youteachtk.epsonrasimulator.runtime.workcell.*
import org.junit.Assert.*
import org.junit.Test

class TrainingCellSensorTest {
    private val source = DigitalIoAddress(64)
    private val destination = DigitalIoAddress(65)

    @Test fun setupReflectsActualPartPresenceBeforeClockAndRejectsManualSensorOverride() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        runtime.dispatch(RuntimeCommand.ConfigureTrainingCell(SchoolGripper.config()))
        assertEquals(true, runtime.state.ioState.inputs[source])
        assertEquals(false, runtime.state.ioState.inputs[destination])
        assertEquals(2, runtime.state.workcellState.bindings.filterIsInstance<SignalBinding.SensorToInput>().size)
        val before = runtime.state
        assertThrows(IllegalArgumentException::class.java) {
            runtime.dispatch(RuntimeCommand.SetDigitalInput(source, false))
        }
        assertEquals(before, runtime.state)
    }

    @Test fun sourceStaysDetectedWhileClosingThenClearsOnLiftAndDestinationDetectsReleasedPart() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        runtime.dispatch(RuntimeCommand.ConfigureTrainingCell(SchoolGripper.config()))
        runtime.dispatch(RuntimeCommand.StartTask(TrainingSequence.TASK_ID))
        runtime.dispatch(RuntimeCommand.StartClock)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(2000))
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(2000))
        assertEquals(true, runtime.state.ioState.inputs[source])
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
        assertTrue(TrainingCellFactory.PART_ID in runtime.state.workcellState.attachments)
        assertEquals(true, runtime.state.ioState.inputs[source])
        var carriedAway = false
        repeat(180) {
            runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
            assertNull(runtime.state.collisionStop)
            if (TrainingCellFactory.PART_ID in runtime.state.workcellState.attachments &&
                runtime.state.ioState.inputs[source] == false) carriedAway = true
        }
        assertTrue(carriedAway)
        assertEquals(TaskStatus.FINISHED, runtime.state.taskState.tasks.getValue(TrainingSequence.TASK_ID).status)
        assertTrue(runtime.state.workcellState.attachments.isEmpty())
        assertEquals(false, runtime.state.ioState.inputs[source])
        assertEquals(true, runtime.state.ioState.inputs[destination])
    }

    @Test fun restoreRebuildsSensorsAndRemovalLeavesNoBindingsOrStalePresence() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val config = SchoolGripper.config()
        runtime.restoreLocalPersistentSession(runtime.state.activeRobotId, runtime.state.jointState.values,
            emptyMap(), config)
        assertEquals(true, runtime.state.ioState.inputs[source])
        assertEquals(false, runtime.state.ioState.inputs[destination])
        runtime.dispatch(RuntimeCommand.RemoveTrainingCell)
        assertTrue(runtime.state.workcellState.bindings.isEmpty())
        assertTrue(runtime.state.workcellState.entities.values.none { it.sensor != null })
        assertEquals(false, runtime.state.ioState.inputs[source])
        assertEquals(false, runtime.state.ioState.inputs[destination])
        runtime.dispatch(RuntimeCommand.SetDigitalInput(source, true))
        assertEquals(true, runtime.state.ioState.inputs[source])
    }
}
