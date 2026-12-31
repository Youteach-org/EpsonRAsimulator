package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.*
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.C4PointCapture
import mx.youteachtk.epsonrasimulator.kinematics.Vector3
import org.junit.Assert.*
import org.junit.Test

class EpsonConditionalSourceTest {
    private fun setup(source: String): Pair<SharedRuntime, EpsonSourceProgramController> {
        val files = EpsonProjectFileStore(); val writer = Any()
        check(files.acquire(writer)); check(files.commit(writer, "main.prg", source.toByteArray())); files.release(writer)
        val runtime = AppRuntimeFactory.createDefault().runtime
        return runtime to EpsonSourceProgramController(runtime, files)
    }
    private fun SharedRuntime.input(index: Int, value: Boolean) = dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(index), value))
    private fun SharedRuntime.output(index: Int) = state.ioState.outputs[DigitalIoAddress(index)] == true

    @Test fun conditionSamplesInputAfterRuntimeWaitRatherThanAtOpenOrStart() {
        for (sensor in listOf(false, true)) {
            val (runtime, controller) = setup("""
                Function main
                  Wait Sw(1) = On
                  If Sw(2) = On Then
                    On 73
                  Else
                    On 74
                  EndIf
                  On 75
                Fend
            """.trimIndent())
            runtime.input(2, !sensor)
            assertTrue(controller.open()); assertTrue(controller.start(Any(), "main"))
            assertFalse(runtime.output(73)); assertFalse(runtime.output(74))
            runtime.input(2, sensor); runtime.input(1, true)
            assertEquals(sensor, runtime.output(73)); assertEquals(!sensor, runtime.output(74))
            assertTrue(runtime.output(75))
            assertEquals(TaskStatus.FINISHED, runtime.state.taskState.tasks.values.single().status)
        }
    }

    @Test fun nestedConditionsCallsAndBoundedLoopsKeepIndependentRuntimeDecisions() {
        val (runtime, controller) = setup("""
            Function main
              Integer i
              For i = 1 To 2
                Wait Sw(i) = On
                Call decide
              Next i
              If Sw(9) = Off Then
              EndIf
              On 75
            Fend
            Function decide
              If Sw(7) = On Then
                If Sw(8) = Off Then
                  On 73
                Else
                  Off 73
                EndIf
              Else
                On 74
              EndIf
            Fend
        """.trimIndent())
        assertTrue(controller.open()); assertTrue(controller.start(Any(), "main"))
        runtime.input(7, true); runtime.input(1, true)
        assertTrue(runtime.output(73)); assertFalse(runtime.output(74)); assertFalse(runtime.output(75))
        runtime.input(7, false); runtime.input(2, true)
        assertTrue(runtime.output(74)); assertTrue(runtime.output(75))
    }

    @Test fun unselectedUnreachableMotionRejectsWholeStartBeforeOutputs() {
        val (runtime, controller) = setup("""
            Function main
              On 73
              If Sw(7) = On Then
                Go JA(10,0,0,0,0,0)
              Else
                Go XY(1500,1500,1500,0,0,0)
              EndIf
            Fend
        """.trimIndent())
        runtime.input(7, true)
        assertTrue(controller.open()); assertFalse(controller.start(Any(), "main"))
        assertFalse(runtime.output(73)); assertTrue(runtime.state.taskState.tasks.isEmpty())
    }

    @Test fun branchSpecificSpeedCarriesIntoItsOwnContinuation() {
        for (sensor in listOf(false, true)) {
            val (runtime, controller) = setup("""
                Function main
                  If Sw(7) = On Then
                    Speed 25
                    Go JA(10,0,0,0,0,0)
                  Else
                    Speed 50
                    Go JA(-10,0,0,0,0,0)
                  EndIf
                  Go JA(0,0,0,0,0,0)
                  On 73
                Fend
            """.trimIndent())
            runtime.input(7, sensor)
            assertTrue(controller.open()); assertTrue(controller.start(Any(), "main"))
            val moves = runtime.state.taskState.tasks.values.single().program.actions.filterIsInstance<SimAction.MoveJoints>()
            assertEquals(listOf(8000L, 8000L, 4000L, 4000L), moves.map { it.durationMillis })
            runtime.dispatch(RuntimeCommand.AdvanceSimulation(if (sensor) 8000 else 4000))
            assertEquals(if (sensor) 10.0 else -10.0, runtime.state.jointState[0], 0.0001)
            runtime.dispatch(RuntimeCommand.AdvanceSimulation(if (sensor) 8000 else 4000))
            assertEquals(0.0, runtime.state.jointState[0], 0.0001)
            assertTrue(runtime.output(73))
        }
    }

    @Test fun cartesianContinuationIsPreplannedFromEachBranchOwnEndPose() {
        val a = JointState(listOf(20.0,-20.0,35.0,20.0,-25.0,-15.0))
        val b = JointState(listOf(22.0,-20.0,35.0,20.0,-25.0,-15.0))
        val pose = C4PointCapture.capture("a", a).pose
        val target = pose.copy(x = pose.x + 20, y = pose.y + 15)
        val xy = listOf(target.x,target.y,target.z,target.rz,target.ry,target.rx).joinToString(",")
        val (runtime, controller) = setup("""
            Function main
              If Sw(7) = On Then
                Go JA(${a.values.joinToString(",")})
              Else
                Go JA(${b.values.joinToString(",")})
              EndIf
              Move XY($xy)
            Fend
        """.trimIndent())
        assertTrue(controller.open()); assertTrue(controller.start(Any(), "main"))
        val actions = runtime.state.taskState.tasks.values.single().program.actions
        val jump = actions.indexOfFirst { it is SimAction.Jump }
        for ((seed, branch) in listOf(a to actions.subList(1, jump), b to actions.drop(jump + 1))) {
            val start = C4PointCapture.capture("start", seed).pose
            val origin = Vector3(start.x,start.y,start.z)
            val delta = Vector3(target.x-start.x,target.y-start.y,target.z-start.z)
            val lengthSquared = delta.x*delta.x+delta.y*delta.y+delta.z*delta.z
            val moves = branch.filterIsInstance<SimAction.MoveJoints>()
            assertEquals(seed, moves.first().target)
            assertTrue(moves.size > 1)
            for (move in moves.drop(1)) {
                assertTrue(move.cartesianContinuation)
                val sample = C4PointCapture.capture("sample", move.target).pose
                val offset = Vector3(sample.x,sample.y,sample.z)-origin
                val fraction = (offset.x*delta.x+offset.y*delta.y+offset.z*delta.z)/lengthSquared
                assertTrue((offset-delta*fraction).length < 0.04)
            }
        }
    }

    @Test fun pauseAndDisconnectDoNotExecuteOrReplayPendingCondition() {
        val (runtime, controller) = setup("""
            Function main
              Wait Sw(1) = On
              If Sw(7) = Off Then
                On 73
              Else
                On 74
              EndIf
            Fend
        """.trimIndent())
        val owner = Any()
        assertTrue(controller.open()); assertTrue(controller.start(owner, "main"))
        assertTrue(controller.controlAll(owner, EpsonTaskControl.PAUSE))
        runtime.input(1, true)
        assertFalse(runtime.output(73)); assertFalse(runtime.output(74))
        assertTrue(controller.controlAll(owner, EpsonTaskControl.RESUME))
        assertTrue(runtime.output(73)); assertFalse(runtime.output(74))
        runtime.input(1, false)
        assertTrue(controller.start(owner, "main"))
        controller.disconnect(owner)
        runtime.input(1, true); runtime.input(7, true)
        val nextPeer = EpsonProgramProtocol(123, controller)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(1000))
        assertFalse(runtime.output(74))
        assertEquals(TaskStatus.ABORTED, runtime.state.taskState.tasks.values.single().status)
        nextPeer.close()
    }

    @Test(timeout = 3000) fun malformedDeadArmAndExcessiveBranchesRejectWithoutEffects() {
        val excessive = List(20) { "If Sw(7) = On Then\nEndIf" }.joinToString("\n")
        for (body in listOf(
            "If Sw(7) = On Then\nOn 73", "Else\nOn 73", "EndIf\nOn 73",
            "If Sw(7) = On Then\nElse\nElse\nEndIf", "If Sw(7) Then\nEndIf",
            "If Sw(4096) = On Then\nOn 73\nEndIf",
            "If Sw(7) = On Then\nOn 73\nElse\nUnsupported\nEndIf",
            "If Sw(7) = On Then\nElse\nCall main\nEndIf",
            "Integer i\nFor i = 2 To 1\nIf Sw(7) = On Then\nCall missing\nEndIf\nNext i",
            "Integer i\nIf Sw(7) = On Then\ni = 1\nElse\ni = 2\nEndIf\nOn i",
            excessive
        )) {
            val (runtime, controller) = setup("Function main\n$body\nFend")
            assertFalse(body, controller.open())
            assertTrue(runtime.state.taskState.tasks.isEmpty()); assertFalse(runtime.output(73))
        }
    }

    @Test fun equalCompileTimeEnvironmentsAllowLoopsInsideBothArms() {
        val (runtime, controller) = setup("""
            Function main
              Integer i
              If Sw(7) = On Then
                For i = 1 To 2
                  On 73
                Next i
              Else
                For i = 1 To 2
                  On 74
                Next i
              EndIf
              On i
            Fend
        """.trimIndent())
        assertTrue(controller.open()); assertTrue(controller.start(Any(), "main"))
        assertFalse(runtime.output(73)); assertTrue(runtime.output(74)); assertTrue(runtime.output(3))
    }

    @Test fun forwardBranchTargetsAreValidatedAndSingleStepSamplesCurrentInput() {
        val id = TaskId("branch-test")
        for (action in listOf(SimAction.Jump(-1), SimAction.Jump(2),
            SimAction.BranchInput(DigitalIoAddress(7), true, -1),
            SimAction.BranchInput(DigitalIoAddress(7), true, 2))) {
            try { TaskProgram(id, "invalid", listOf(action)); fail("Invalid jump accepted") }
            catch (_: IllegalArgumentException) { }
        }
        val runtime = AppRuntimeFactory.createDefault().runtime
        val program = TaskProgram(id, "branch", listOf(
            SimAction.WaitForInput(DigitalIoAddress(1)),
            SimAction.BranchInput(DigitalIoAddress(7), true, 2),
            SimAction.SetOutput(DigitalIoAddress(73), true), SimAction.Jump(1),
            SimAction.SetOutput(DigitalIoAddress(74), true)))
        runtime.dispatch(RuntimeCommand.LoadTask(program)); runtime.dispatch(RuntimeCommand.StartTask(id))
        runtime.dispatch(RuntimeCommand.HaltTask(id)); runtime.input(1, true)
        runtime.dispatch(RuntimeCommand.StepTask(id))
        runtime.input(7, false)
        runtime.dispatch(RuntimeCommand.StepTask(id))
        assertEquals(4, runtime.state.taskState.tasks.getValue(id).actionIndex)
        assertFalse(runtime.output(73)); assertFalse(runtime.output(74))
        runtime.dispatch(RuntimeCommand.StepTask(id))
        assertTrue(runtime.output(74))
    }
}
