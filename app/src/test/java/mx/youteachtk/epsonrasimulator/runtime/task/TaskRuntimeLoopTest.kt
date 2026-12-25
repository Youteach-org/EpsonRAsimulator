package mx.youteachtk.epsonrasimulator.runtime.task

import mx.youteachtk.epsonrasimulator.runtime.io.*
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.domain.*
import mx.youteachtk.epsonrasimulator.kinematics.Vector3
import mx.youteachtk.epsonrasimulator.runtime.tool.*
import mx.youteachtk.epsonrasimulator.runtime.workcell.AxisAlignedBox
import org.junit.Assert.*
import org.junit.Test

class TaskRuntimeLoopTest {
    private fun gripperRuntime(): SharedRuntime {
        val r=AppRuntimeFactory.createDefault().runtime
        val tool=FunctionalToolDefinition(ToolRuntimeId("loop-gripper"),ToolDefinition("loop-gripper","Loop gripper"),
            gripper=TwoFingerGripperSpec(60.0,20.0,40.0,AxisAlignedBox(halfExtents=Vector3(1.0,1.0,1.0)),DigitalIoAddress(7)))
        r.dispatch(RuntimeCommand.RegisterFunctionalTool(tool));r.dispatch(RuntimeCommand.SelectFunctionalTool(tool.id))
        return r
    }
    @Test(timeout=5000) fun satisfiedGripperBackedgeSharesQuantumAndStops() {
        val r=gripperRuntime();val id=TaskId("gripper-loop")
        r.dispatch(RuntimeCommand.LoadTask(TaskProgram(id,"loop",listOf(SimAction.WaitForGripper(ToolRuntimeId("loop-gripper"),false),SimAction.JumpTo(0)))))
        r.dispatch(RuntimeCommand.StartTask(id))
        assertEquals(TaskStatus.RUNNING,r.state.taskState.tasks.getValue(id).status)
        r.dispatch(RuntimeCommand.StopTask(id))
        assertEquals(TaskStatus.ABORTED,r.state.taskState.tasks.getValue(id).status)
        assertNull(r.state.motionOwner)
    }
    @Test fun motionReservationChecksWritesBehindCurrentBackedge() {
        val r=gripperRuntime();val writer=TaskId("loop-writer");val owner=TaskId("new-owner")
        r.dispatch(RuntimeCommand.LoadTask(TaskProgram(writer,"writer",listOf(SimAction.SetOutputByte(0,TaskNumericExpression.Number(0.0)),SimAction.Delay(1000),SimAction.JumpTo(0)))))
        r.dispatch(RuntimeCommand.StartTask(writer))
        assertEquals(1,r.state.taskState.tasks.getValue(writer).actionIndex)
        r.dispatch(RuntimeCommand.LoadTask(TaskProgram(owner,"owner",listOf(SimAction.MoveJoints(r.state.jointState,1000)))))
        val before=r.state
        assertThrows(IllegalArgumentException::class.java) {r.dispatch(RuntimeCommand.StartTask(owner))}
        assertEquals(before,r.state)
    }
    @Test fun invalidTargetsRejectAndSelfJumpYieldsForStop() {
        val id=TaskId("backedge")
        for(target in listOf(-1,2,Int.MAX_VALUE)) assertThrows(IllegalArgumentException::class.java) {
            TaskProgram(id,"bad",listOf(SimAction.JumpTo(target)))
        }
        val program=TaskProgram(id,"loop",listOf(SimAction.JumpTo(0)))
        val first=TaskRuntime.evaluate(TaskRuntime.start(TaskRuntime.load(TaskRuntimeState(),program),id),IoState(),0)
        assertEquals(TaskStatus.RUNNING,first.taskState.tasks.getValue(id).status)
        val stopped=TaskRuntime.stop(first.taskState,id)
        assertEquals(TaskStatus.ABORTED,TaskRuntime.evaluate(stopped,first.ioState,1).taskState.tasks.getValue(id).status)
    }
    @Test fun backedgeReentersBreakpointAndSingleStepDoesNotRunWholeLoop() {
        val id=TaskId("debug")
        val program=TaskProgram(id,"loop",listOf(SimAction.SetOutput(DigitalIoAddress(20),true),SimAction.JumpTo(0)))
        var state=TaskRuntime.load(TaskRuntimeState(),program)
        state=TaskRuntime.setBreakpoint(state,id,0)
        state=TaskRuntime.start(state,id)
        val halted=TaskRuntime.evaluate(state,IoState(),0)
        assertEquals(TaskStatus.HALTED,halted.taskState.tasks.getValue(id).status)
        val stepped=TaskRuntime.step(halted.taskState,id,halted.ioState,0)
        assertEquals(1,stepped.taskState.tasks.getValue(id).actionIndex)
        assertEquals(TaskStatus.HALTED,stepped.taskState.tasks.getValue(id).status)
        val jumped=TaskRuntime.step(stepped.taskState,id,stepped.ioState,0)
        assertEquals(0,jumped.taskState.tasks.getValue(id).actionIndex)
        assertEquals(TaskStatus.HALTED,jumped.taskState.tasks.getValue(id).status)
    }
    @Test fun immediateActionsYieldWithoutStarvingNextTask() {
        val a=TaskId("a");val b=TaskId("b")
        val actions=List(300) {SimAction.SetOutput(DigitalIoAddress(it),true)}
        var state=TaskRuntime.load(TaskRuntimeState(),TaskProgram(a,"a",actions))
        state=TaskRuntime.load(state,TaskProgram(b,"b",listOf(SimAction.SetOutput(DigitalIoAddress(400),true))))
        state=TaskRuntime.start(TaskRuntime.start(state,a),b)
        val first=TaskRuntime.evaluate(state,IoState(),0)
        assertEquals(256,first.taskState.tasks.getValue(a).actionIndex)
        assertEquals(TaskStatus.RUNNING,first.taskState.tasks.getValue(a).status)
        assertEquals(TaskStatus.FINISHED,first.taskState.tasks.getValue(b).status)
        assertTrue(IoRuntime.output(first.ioState,DigitalIoAddress(400)))
        val second=TaskRuntime.evaluate(first.taskState,first.ioState,1)
        assertEquals(TaskStatus.FINISHED,second.taskState.tasks.getValue(a).status)
    }
}
