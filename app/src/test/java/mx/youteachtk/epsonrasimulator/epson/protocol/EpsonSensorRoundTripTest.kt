package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.File
import mx.youteachtk.epsonrasimulator.kinematics.SimulationPoseTransforms
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import mx.youteachtk.epsonrasimulator.runtime.training.*
import mx.youteachtk.epsonrasimulator.runtime.workcell.WorkcellEntityId
import org.junit.Assert.*
import org.junit.Test

class EpsonSensorRoundTripTest {
    private fun output(runtime: SharedRuntime, address: Int) = runtime.state.ioState.outputs[DigitalIoAddress(address)] == true
    private fun task(runtime: SharedRuntime) = runtime.state.taskState.tasks.values.single { it.program.id != TrainingSequence.TASK_ID }
    private fun runtime() = AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime.also {
        it.dispatch(RuntimeCommand.ConfigureTrainingCell(SchoolGripper.config()))
    }
    private fun start(runtime: SharedRuntime) {
        val files=EpsonProjectFileStore();val writer=Any()
        val source=File("../tools/protocol/examples/UsbSensorRoundTrip.prg").readBytes()
        check(files.acquire(writer));check(files.commit(writer,"main.prg",source));files.release(writer)
        val controller=EpsonSourceProgramController(runtime,files)
        assertTrue("Published round-trip source must compile",controller.open())
        assertTrue(controller.start(Any(),"main"))
    }

    @Test fun publishedRoundTripMovesTheActualPartTwiceAndReturnsItToSource() {
        val runtime=runtime()
        val initial=runtime.state.workcellState.entities.getValue(TrainingCellFactory.PART_ID).pose
        start(runtime)
        var grasps=0;var previousAttached=false;var destinationVerified=false;var inTransit=false
        for(tick in 0 until 900) {
            runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
            assertNull("Unexpected collision: ${runtime.state.collisionStop}",runtime.state.collisionStop)
            val attached=TrainingCellFactory.PART_ID in runtime.state.workcellState.attachments
            if(attached && !previousAttached) grasps++
            previousAttached=attached
            if(attached && runtime.state.ioState.inputs[TrainingCellFactory.SOURCE_INPUT]==false &&
                runtime.state.ioState.inputs[TrainingCellFactory.DESTINATION_INPUT]==false) inTransit=true
            if(output(runtime,76)) destinationVerified=true
            if(task(runtime).status==TaskStatus.FINISHED) break
        }
        assertEquals(TaskStatus.FINISHED,task(runtime).status)
        assertEquals(2,grasps)
        assertTrue(inTransit)
        assertTrue(destinationVerified)
        assertTrue(runtime.state.workcellState.attachments.isEmpty())
        assertEquals(true,runtime.state.ioState.inputs[TrainingCellFactory.SOURCE_INPUT])
        assertEquals(false,runtime.state.ioState.inputs[TrainingCellFactory.DESTINATION_INPUT])
        for(address in listOf(74,76,77)) assertTrue("Expected output $address",output(runtime,address))
        for(address in listOf(0,73,75,78,79,80)) assertFalse("Unexpected output $address",output(runtime,address))
        val actual=SimulationPoseTransforms.fromPose(runtime.state.workcellState.entities.getValue(TrainingCellFactory.PART_ID).pose)
        val expected=SimulationPoseTransforms.fromPose(initial)
        for(row in 0..3) for(column in 0..3) assertEquals(expected[row,column],actual[row,column],1e-5)
        assertEquals(TaskStatus.READY,runtime.state.taskState.tasks.getValue(TrainingSequence.TASK_ID).status)
    }

    @Test fun allInvalidPreflightCombinationsSelectDistinctReasonsWithoutMovement() {
        for(reason in listOf(78,79,80)) {
            val runtime=runtime()
            val part=runtime.state.workcellState.entities.getValue(TrainingCellFactory.PART_ID)
            val destination=runtime.state.workcellState.entities.getValue(TrainingCellFactory.DESTINATION_SENSOR_ID).pose
            when(reason) {
                78 -> runtime.dispatch(RuntimeCommand.SetWorkcellEntityPose(part.id,destination))
                79 -> runtime.dispatch(RuntimeCommand.RemoveWorkcellEntity(part.id))
                80 -> runtime.dispatch(RuntimeCommand.UpsertWorkcellEntity(part.copy(id=WorkcellEntityId("second-station-part"),pose=destination)))
            }
            assertNull(runtime.state.collisionStop)
            assertEquals(reason==80,runtime.state.ioState.inputs[TrainingCellFactory.SOURCE_INPUT])
            assertEquals(reason!=79,runtime.state.ioState.inputs[TrainingCellFactory.DESTINATION_INPUT])
            val joints=runtime.state.jointState
            val entities=runtime.state.workcellState.entities
            start(runtime)
            repeat(10) {
                runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
                assertEquals(joints,runtime.state.jointState)
                assertEquals(entities,runtime.state.workcellState.entities)
                assertTrue(runtime.state.workcellState.attachments.isEmpty())
                assertNull(runtime.state.collisionStop)
            }
            assertEquals(TaskStatus.FINISHED,task(runtime).status)
            assertTrue(output(runtime,75))
            for(address in listOf(78,79,80)) assertEquals(address==reason,output(runtime,address))
            for(address in listOf(0,73,74,76,77)) assertFalse(output(runtime,address))
            assertEquals(TaskStatus.READY,runtime.state.taskState.tasks.getValue(TrainingSequence.TASK_ID).status)
        }
    }
}
