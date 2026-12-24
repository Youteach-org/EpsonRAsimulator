package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.File
import mx.youteachtk.epsonrasimulator.kinematics.SimulationPoseTransforms
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import mx.youteachtk.epsonrasimulator.runtime.training.*
import org.junit.Assert.*
import org.junit.Test

class EpsonSensorPickPlaceTest {
    @Test fun sourceProgramBranchesOnRealSensorsCarriesAndPlacesPart() {
        val runtime=runSample(removePart=false).first
        val state=runtime.state
        assertTrue(state.workcellState.attachments.isEmpty())
        assertEquals(false,state.ioState.inputs[TrainingCellFactory.SOURCE_INPUT])
        assertEquals(true,state.ioState.inputs[TrainingCellFactory.DESTINATION_INPUT])
        assertEquals(false,state.ioState.outputs[DigitalIoAddress(0)])
        assertEquals(true,state.ioState.outputs[DigitalIoAddress(74)])
        assertEquals(false,state.ioState.outputs[DigitalIoAddress(75)])
        val actual=SimulationPoseTransforms.fromPose(state.workcellState.entities.getValue(TrainingCellFactory.PART_ID).pose)
        val config=SchoolGripper.config()
        val expected=SimulationPoseTransforms.fromPose(TrainingCellFactory.partPose(config.place,config))
        for(row in 0..3) for(column in 0..3) assertEquals(expected[row,column],actual[row,column],1e-5)
    }

    @Test fun absentSourcePartTakesElseWithoutMovingOrClosingGripper() {
        val runtime=runSample(removePart=true).first
        assertEquals(listOf(0.0,0.0,0.0,0.0,0.0,0.0),runtime.state.jointState.values)
        assertEquals(false,runtime.state.ioState.outputs[DigitalIoAddress(0)])
        assertEquals(false,runtime.state.ioState.outputs[DigitalIoAddress(74)])
        assertEquals(true,runtime.state.ioState.outputs[DigitalIoAddress(75)])
    }

    @Test fun secondRunWithoutCellResetTakesElseAndLeavesPlacedPartAndJointsUntouched() {
        val (runtime,controller)=runSample(removePart=false)
        assertEquals(true,runtime.state.ioState.outputs[DigitalIoAddress(74)])
        assertEquals(false,runtime.state.ioState.inputs[TrainingCellFactory.SOURCE_INPUT])
        assertEquals(true,runtime.state.ioState.inputs[TrainingCellFactory.DESTINATION_INPUT])
        val joints=runtime.state.jointState
        val part=runtime.state.workcellState.entities.getValue(TrainingCellFactory.PART_ID)
        assertTrue(controller.start(Any(),"main"))
        repeat(10) {
            runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
            assertNull(runtime.state.collisionStop)
            assertEquals(joints,runtime.state.jointState)
            assertEquals(part,runtime.state.workcellState.entities.getValue(TrainingCellFactory.PART_ID))
            assertTrue(runtime.state.workcellState.attachments.isEmpty())
        }
        assertNull("clock=${runtime.state.clockState}; tasks=${runtime.state.taskState.tasks.mapValues { it.value.status to (it.value.actionIndex to it.value.waitingReason) }}; inputs=${runtime.state.ioState.inputs}", runtime.state.motionOwner)
        assertEquals(false,runtime.state.ioState.outputs[DigitalIoAddress(0)])
        assertEquals(false,runtime.state.ioState.outputs[DigitalIoAddress(73)])
        assertEquals(false,runtime.state.ioState.outputs[DigitalIoAddress(74)])
        assertEquals(true,runtime.state.ioState.outputs[DigitalIoAddress(75)])
        assertEquals(false,runtime.state.ioState.inputs[TrainingCellFactory.SOURCE_INPUT])
        assertEquals(true,runtime.state.ioState.inputs[TrainingCellFactory.DESTINATION_INPUT])
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single {
            it.program.id != TrainingSequence.TASK_ID }.status)
        assertEquals(TaskStatus.READY,runtime.state.taskState.tasks.getValue(TrainingSequence.TASK_ID).status)
    }

    private fun runSample(removePart:Boolean):Pair<SharedRuntime,EpsonSourceProgramController> {
        val runtime=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        runtime.dispatch(RuntimeCommand.ConfigureTrainingCell(SchoolGripper.config()))
        if(removePart) runtime.dispatch(RuntimeCommand.RemoveWorkcellEntity(TrainingCellFactory.PART_ID))
        val source=File("../tools/protocol/examples/UsbSensorPickPlace.prg").readBytes()
        val files=EpsonProjectFileStore();val writer=Any()
        check(files.acquire(writer));check(files.commit(writer,"main.prg",source));files.release(writer)
        val controller=EpsonSourceProgramController(runtime,files)
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        var attached=false;var carriedAway=false
        repeat(600) {
            runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
            assertNull("Unexpected collision: ${runtime.state.collisionStop}",runtime.state.collisionStop)
            if(TrainingCellFactory.PART_ID in runtime.state.workcellState.attachments) {
                attached=true
                if(runtime.state.ioState.inputs[TrainingCellFactory.SOURCE_INPUT]==false) carriedAway=true
            }
        }
        val remote=runtime.state.taskState.tasks.values.single { it.program.id != TrainingSequence.TASK_ID }
        assertEquals(TaskStatus.FINISHED,remote.status)
        assertEquals(!removePart,attached)
        assertEquals(!removePart,carriedAway)
        assertEquals(TaskStatus.READY,runtime.state.taskState.tasks.getValue(TrainingSequence.TASK_ID).status)
        return runtime to controller
    }
}
