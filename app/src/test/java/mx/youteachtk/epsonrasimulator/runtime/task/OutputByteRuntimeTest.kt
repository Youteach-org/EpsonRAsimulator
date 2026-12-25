package mx.youteachtk.epsonrasimulator.runtime.task

import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonProjectFileStore
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonSourceProgramController
import mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.*
import mx.youteachtk.epsonrasimulator.domain.ToolDefinition
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.Vector3
import mx.youteachtk.epsonrasimulator.runtime.tool.*
import mx.youteachtk.epsonrasimulator.runtime.workcell.*
import org.junit.Assert.*
import org.junit.Test

class OutputByteRuntimeTest {
    @Test fun sourceByteWriteUpdatesAllBitsAndReadback() {
        val files = EpsonProjectFileStore()
        val writer = Any()
        check(files.acquire(writer))
        check(files.commit(writer, "main.prg", "Function main\nOut 9, 165\nIf Out(9)=165 Then\nOn 80\nEndIf\nFend".toByteArray()))
        files.release(writer)
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonSourceProgramController(runtime, files)
        assertTrue(controller.open())
        assertTrue(controller.start(Any(), "main"))
        assertEquals(listOf(true,false,true,false,false,true,false,true), (72..79).map { runtime.state.ioState.outputs[DigitalIoAddress(it)] == true })
        assertTrue(runtime.state.ioState.outputs[DigitalIoAddress(80)] == true)
    }

    @Test fun byteExpressionReadsPreWriteSnapshotOnceAndPreservesOtherBits() {
        val id = TaskId("byte")
        val initial = IoState(outputs = mapOf(DigitalIoAddress(72) to true, DigitalIoAddress(71) to true, DigitalIoAddress(80) to true))
        val action = SimAction.SetOutputByte(9, TaskNumericExpression.Binary('+', TaskNumericExpression.OutputByte(9), TaskNumericExpression.Number(1.0)))
        val tasks = TaskRuntime.start(TaskRuntime.load(TaskRuntimeState(), TaskProgram(id,"Byte",listOf(action))),id)
        val result = TaskRuntime.evaluate(tasks,initial,0)
        assertEquals(2, IoRuntime.outputByte(result.ioState,9))
        assertTrue(IoRuntime.output(result.ioState,DigitalIoAddress(71)))
        assertTrue(IoRuntime.output(result.ioState,DigitalIoAddress(80)))
        assertEquals(TaskStatus.FINISHED,result.taskState.tasks.getValue(id).status)
    }

    @Test fun invalidEvaluatedValuesAbortWithoutWritingAnyBitOrFollowingAction() {
        for (value in listOf(-1.0, 256.0, 1.5)) {
            val id = TaskId("invalid")
            val initial = IoState(outputs = mapOf(DigitalIoAddress(72) to true))
            val program = TaskProgram(id,"Invalid",listOf(SimAction.SetOutputByte(9,TaskNumericExpression.Number(value)),SimAction.SetOutput(DigitalIoAddress(80),true)))
            val tasks = TaskRuntime.start(TaskRuntime.load(TaskRuntimeState(),program),id)
            val result = TaskRuntime.evaluate(tasks,initial,0)
            assertEquals(initial,result.ioState)
            assertEquals(TaskStatus.ABORTED,result.taskState.tasks.getValue(id).status)
        }
    }

    @Test fun boundariesAndSteppingKeepOneByteOneAction() {
        val id = TaskId("step")
        val program = TaskProgram(id,"Step",listOf(SimAction.SetOutputByte(511,TaskNumericExpression.Number(255.0)),SimAction.SetOutputByte(0,TaskNumericExpression.Number(0.0))))
        val tasks = TaskRuntime.pause(TaskRuntime.start(TaskRuntime.load(TaskRuntimeState(),program),id),id)
        val initial = IoState(outputs = mapOf(DigitalIoAddress(0) to true))
        val result = TaskRuntime.step(tasks,id,initial,0)
        assertEquals(255.0,TaskNumericExpression.OutputByte(511).value(emptyMap(),result.ioState),0.0)
        assertTrue(IoRuntime.output(result.ioState,DigitalIoAddress(0)))
        assertEquals(TaskStatus.HALTED,result.taskState.tasks.getValue(id).status)
        assertEquals(1,result.taskState.tasks.getValue(id).actionIndex)
        for (port in listOf(-1,512,Int.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { SimAction.SetOutputByte(port,TaskNumericExpression.Number(0.0)) }
            assertThrows(IllegalArgumentException::class.java) { TaskNumericExpression.OutputByte(port).value(emptyMap(),initial) }
        }
    }

    private fun gripperRuntime(): SharedRuntime {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val tool = FunctionalToolDefinition(ToolRuntimeId("byte-gripper"),ToolDefinition("byte-gripper","Byte gripper"),
            gripper = TwoFingerGripperSpec(60.0,20.0,40.0,AxisAlignedBox(halfExtents=Vector3(1.0,1.0,1.0)),DigitalIoAddress(7)))
        runtime.dispatch(RuntimeCommand.RegisterFunctionalTool(tool))
        runtime.dispatch(RuntimeCommand.SelectFunctionalTool(tool.id))
        return runtime
    }

    @Test fun byteContainingOwnedGripperRejectsWholeTaskBeforeAnyOutput() {
        val runtime=gripperRuntime()
        val owner=TaskId("owner"); val writer=TaskId("writer")
        runtime.dispatch(RuntimeCommand.LoadTask(TaskProgram(owner,"Owner",listOf(SimAction.MoveJoints(JointState(listOf(20.0,-20.0,30.0,25.0,15.0,40.0)),2000)))))
        runtime.dispatch(RuntimeCommand.StartTask(owner))
        runtime.dispatch(RuntimeCommand.LoadTask(TaskProgram(writer,"Writer",listOf(SimAction.SetOutput(DigitalIoAddress(80),true),SimAction.SetOutputByte(0,TaskNumericExpression.Number(1.0))))))
        val before=runtime.state
        assertThrows(IllegalArgumentException::class.java) { runtime.dispatch(RuntimeCommand.StartTask(writer)) }
        assertEquals(before,runtime.state)
    }

    @Test fun byteOutputUsesExistingGripperAnimation() {
        val runtime=gripperRuntime(); val id=TaskId("close")
        runtime.dispatch(RuntimeCommand.LoadTask(TaskProgram(id,"Close",listOf(SimAction.SetOutputByte(0,TaskNumericExpression.Number(128.0)),SimAction.WaitForGripper(ToolRuntimeId("byte-gripper"),true)))))
        runtime.dispatch(RuntimeCommand.StartTask(id))
        runtime.dispatch(RuntimeCommand.StartClock)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(500))
        assertEquals(40.0,runtime.state.toolState.gripperStates.getValue(ToolRuntimeId("byte-gripper")).openingWidthMm,0.0)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(500))
        assertEquals(20.0,runtime.state.toolState.gripperStates.getValue(ToolRuntimeId("byte-gripper")).openingWidthMm,0.0)
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.getValue(id).status)
    }

    @Test fun legacyStartRejectsByteBeforeReservingTaskId() {
        val id=TaskId("legacy-byte")
        val io=IoRuntime(IoLayout(0..15,0..15))
        val runtime=TaskRuntime(mx.youteachtk.epsonrasimulator.runtime.clock.SimulationClock(),io)
        val unsupported=TaskProgram(id,"Byte",listOf(SimAction.SetOutputByte(0,TaskNumericExpression.Number(255.0))))
        assertThrows(IllegalArgumentException::class.java) { runtime.start(id,unsupported) }
        val supported=TaskProgram(id,"Bit",listOf(SimAction.SetOutput(DigitalIoAddress(0),true)))
        assertEquals(TaskStatus.FINISHED,runtime.start(id,supported).status)
        assertTrue(io.readOutput(0))
        assertFalse(io.readOutput(1))
    }
}
