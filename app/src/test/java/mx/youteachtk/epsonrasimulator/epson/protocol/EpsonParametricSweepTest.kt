package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.File
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.C4PointCapture
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import org.junit.Assert.*
import org.junit.Test

class EpsonParametricSweepTest {
    private fun setup(source: String): Pair<SharedRuntime, EpsonSourceProgramController> {
        val files = EpsonProjectFileStore()
        val owner = Any()
        check(files.acquire(owner))
        check(files.commit(owner, "main.prg", source.toByteArray()))
        files.release(owner)
        val runtime = AppRuntimeFactory.createDefault(mountSchoolGripper = true).runtime
        return runtime to EpsonSourceProgramController(runtime, files)
    }
    private fun fixture() = sequenceOf(
        File("../tools/protocol/examples/UsbParametricSweep.prg"),
        File("tools/protocol/examples/UsbParametricSweep.prg")
    ).first { it.isFile }.readText()

    @Test fun guardedSweepMovesEveryAxisAndCompletesCartesianLoopAfterPause() {
        val (r, c) = setup(fixture())
        val owner = Any()
        assertTrue(c.open())
        assertTrue(c.start(owner, "main"))
        r.dispatch(RuntimeCommand.AdvanceSimulation(200))
        assertTrue(c.controlAll(owner, EpsonTaskControl.PAUSE))
        val paused = r.state.jointState
        r.dispatch(RuntimeCommand.AdvanceSimulation(1000))
        assertEquals(paused, r.state.jointState)
        assertEquals(2, IoRuntime.outputByte(r.state.ioState, 9))
        assertTrue(c.controlAll(owner, EpsonTaskControl.RESUME))
        val min = DoubleArray(6) { Double.POSITIVE_INFINITY }
        val max = DoubleArray(6) { Double.NEGATIVE_INFINITY }
        repeat(900) { tick ->
            r.dispatch(RuntimeCommand.AdvanceSimulation(100))
            assertNull("Collision at $tick: ${r.state.collisionStop}", r.state.collisionStop)
            r.state.jointState.values.forEachIndexed { index, v ->
                min[index] = minOf(min[index], v)
                max[index] = maxOf(max[index], v)
            }
        }
        val task = r.state.taskState.tasks.values.single()
        assertEquals(task.failureMessage, TaskStatus.FINISHED, task.status)
        assertEquals(53, IoRuntime.outputByte(r.state.ioState, 9))
        assertNull(r.state.motionOwner)
        for (axis in 0..5) assertTrue("Axis $axis did not sweep", max[axis] - min[axis] > 10)
        val expected = C4PointCapture.capture("seed", JointState(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0))).pose
        val end = C4PointCapture.capture("end", r.state.jointState).pose
        assertEquals(expected.x, end.x, 0.02)
        assertEquals(expected.y, end.y, 0.02)
        assertEquals(expected.z, end.z, 0.02)
    }

    @Test fun stoppingSweepPreventsSuccessAndAllowsFreshExecution() {
        val (r, c) = setup(fixture())
        val owner = Any()
        assertTrue(c.open()); assertTrue(c.start(owner, "main"))
        r.dispatch(RuntimeCommand.AdvanceSimulation(500))
        assertTrue(c.controlAll(owner, EpsonTaskControl.ABORT))
        val stopped = r.state.jointState
        r.dispatch(RuntimeCommand.AdvanceSimulation(1000))
        assertEquals(stopped, r.state.jointState)
        assertEquals(TaskStatus.ABORTED, r.state.taskState.tasks.values.single().status)
        assertEquals(2, IoRuntime.outputByte(r.state.ioState, 9))
        assertNull(r.state.motionOwner)
        assertTrue(c.start(owner, "main"))
        repeat(900) { r.dispatch(RuntimeCommand.AdvanceSimulation(100)) }
        assertEquals(TaskStatus.FINISHED, r.state.taskState.tasks.values.single().status)
        assertEquals(53, IoRuntime.outputByte(r.state.ioState, 9))
    }

    @Test fun nestedMathCallsPreserveArgumentEvaluationOrder() {
        val (r,c) = setup("""
            Global Double counter
            Function main
              Double result
              counter=0
              result=Atan2(nextValue(),nextValue())
              If Abs(result-1.1071487177940904)<0.000000001 And counter=2 Then
                Out 9,53
              EndIf
            Fend
            Function nextValue As Double
              counter=counter+1
              nextValue=counter
            Fend
        """.trimIndent())
        assertTrue(c.open()); assertTrue(c.start(Any(),"main"))
        assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.values.single().status)
        assertEquals(53,IoRuntime.outputByte(r.state.ioState,9))
    }
}
