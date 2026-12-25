package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.File
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import mx.youteachtk.epsonrasimulator.runtime.training.*
import org.junit.Assert.*
import org.junit.Test

class EpsonInputSnapshotTest {
    private fun output(r: SharedRuntime, n: Int) = r.state.ioState.outputs[DigitalIoAddress(n)] == true
    private fun task(r: SharedRuntime) = r.state.taskState.tasks.values.single { it.program.id != TrainingSequence.TASK_ID }
    private fun runtime() = AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime.also {
        it.dispatch(RuntimeCommand.ConfigureTrainingCell(SchoolGripper.config()))
    }
    private fun controller(r: SharedRuntime): EpsonSourceProgramController {
        val files=EpsonProjectFileStore();val writer=Any()
        check(files.acquire(writer))
        check(files.commit(writer,"main.prg",File("../tools/protocol/examples/UsbInputSnapshot.prg").readBytes()))
        files.release(writer)
        return EpsonSourceProgramController(r,files).also { assertTrue("Published input snapshot source must compile",it.open()) }
    }
    private fun tick(r: SharedRuntime) {
        r.dispatch(RuntimeCommand.AdvanceSimulation(100))
        assertNull("Unexpected collision: ${r.state.collisionStop}",r.state.collisionStop)
    }
    private fun finish(r: SharedRuntime) {
        for(i in 0 until 900) {
            if(task(r).status==TaskStatus.FINISHED) break
            tick(r)
        }
        assertEquals(TaskStatus.FINISHED,task(r).status)
    }

    @Test fun inputSnapshotsSurviveLiveSensorChangeAndResetOnFreshRun() {
        val r=runtime();val controller=controller(r);val peer=Any()
        assertTrue(controller.start(peer,"main"))
        var grasps=0;var attached=false
        for(i in 0 until 900) {
            tick(r)
            val now=TrainingCellFactory.PART_ID in r.state.workcellState.attachments
            if(now && !attached) grasps++
            attached=now
            if(output(r,76)) break
        }
        assertEquals(1,grasps)
        assertTrue(output(r,76));assertFalse(output(r,77));assertFalse(output(r,74))
        assertEquals(true,r.state.ioState.inputs[TrainingCellFactory.DESTINATION_INPUT])
        val id=task(r).program.id
        val slot=r.state.taskState.order.indexOf(id)+1
        assertTrue(controller.control(peer,slot,EpsonTaskControl.PAUSE))
        val pausedTask=task(r);val pose=r.state.jointState;val cell=r.state.workcellState
        repeat(30) { tick(r) }
        assertEquals(pausedTask,task(r));assertEquals(pose,r.state.jointState);assertEquals(cell,r.state.workcellState)
        assertTrue(controller.control(peer,slot,EpsonTaskControl.RESUME))
        for(i in 0 until 900) {
            tick(r)
            val now=TrainingCellFactory.PART_ID in r.state.workcellState.attachments
            if(now && !attached) grasps++
            attached=now
            if(task(r).status==TaskStatus.FINISHED) break
        }
        assertEquals(TaskStatus.FINISHED,task(r).status);assertEquals(2,grasps)
        assertEquals(true,r.state.ioState.inputs[TrainingCellFactory.SOURCE_INPUT])
        assertEquals(false,r.state.ioState.inputs[TrainingCellFactory.DESTINATION_INPUT])
        for(n in listOf(74,76,77)) assertTrue(output(r,n))
        for(n in listOf(0,73,75)) assertFalse(output(r,n))
        assertTrue(r.state.workcellState.attachments.isEmpty())
        // Reuse the controller but remove the part: stale station=1 must not grant success.
        r.dispatch(RuntimeCommand.RemoveWorkcellEntity(TrainingCellFactory.PART_ID))
        val still=r.state.jointState
        assertTrue(controller.start(peer,"main"));finish(r)
        assertEquals(still,r.state.jointState)
        assertTrue(output(r,75))
        for(n in listOf(0,73,74,76,77)) assertFalse(output(r,n))
        assertNull(r.state.motionOwner)
        assertEquals(TaskStatus.READY,r.state.taskState.tasks.getValue(TrainingSequence.TASK_ID).status)
    }

    @Test fun disconnectAfterOutboundSnapshotPreventsReturnAndLaterSuccess() {
        val r=runtime();val controller=controller(r);val peer=Any()
        assertTrue(controller.start(peer,"main"))
        for(i in 0 until 900) { tick(r);if(output(r,76)) break }
        assertTrue(output(r,76));assertFalse(output(r,77))
        controller.disconnect(peer)
        assertEquals(TaskStatus.ABORTED,task(r).status)
        val taskAfterStop=task(r);val joints=r.state.jointState;val cell=r.state.workcellState
        repeat(100) { tick(r) }
        assertEquals(taskAfterStop,task(r));assertEquals(joints,r.state.jointState);assertEquals(cell,r.state.workcellState)
        assertFalse(output(r,74));assertFalse(output(r,77));assertNull(r.state.motionOwner)
    }
}
