package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.C4PointCapture
import mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory
import mx.youteachtk.epsonrasimulator.runtime.SharedRuntime
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration
import org.junit.Assert.*
import org.junit.Test

class EpsonPartialStaticMotionTest {
    private data class Session(val runtime: SharedRuntime, val controller: EpsonSourceProgramController)

    private fun session(undefinedMask: Int): Session {
        val pose = C4PointCapture.capture("Target", JointState(listOf(20.0, -20.0, 35.0, 20.0, -25.0, -15.0))).pose
        val table = EpsonPointTable.encode(mapOf(7 to EpsonPointData(pose,
            configuration = TaskPointConfiguration.NATIVE_XY, undefinedMask = undefinedMask)))
        val files = EpsonProjectFileStore()
        val uploader = Any()
        check(files.acquire(uploader))
        check(files.commit(uploader, "robot1.pts", table))
        check(files.commit(uploader, "main.prg", "Function main\nTool 0\nOn 73\nGo P7\nOut 9,62\nFend".toByteArray()))
        files.release(uploader)
        val runtime = AppRuntimeFactory.createDefault().runtime
        return Session(runtime, EpsonSourceProgramController(runtime, files))
    }

    @Test fun staticGoRejectsEveryUndefinedPoseComponentBeforeLoadingOrChangingOutputs() {
        val complete = session(448)
        assertTrue(complete.controller.lastOpenError, complete.controller.open())
        assertTrue("The fully defined control fixture must be reachable", complete.controller.start(Any(), "main"))

        for (axis in 0..5) {
            // Retain reachable numeric backing values; the mask, not their values,
            // makes one component undefined in this otherwise valid native table.
            val partial = session(448 or (1 shl axis))
            assertTrue(partial.controller.lastOpenError, partial.controller.open())
            val jointsBefore = partial.runtime.state.jointState
            assertFalse("Static Go accepted undefined pose component $axis", partial.controller.start(Any(), "main"))
            assertTrue(partial.runtime.state.taskState.tasks.isEmpty())
            assertEquals(jointsBefore, partial.runtime.state.jointState)
            assertEquals(0, IoRuntime.outputByte(partial.runtime.state.ioState, 9))
            assertNull(partial.runtime.state.motion)
        }
    }
}
