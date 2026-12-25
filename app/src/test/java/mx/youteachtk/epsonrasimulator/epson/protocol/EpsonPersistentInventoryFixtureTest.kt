package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory
import mx.youteachtk.epsonrasimulator.runtime.RuntimeCommand
import mx.youteachtk.epsonrasimulator.runtime.SharedRuntime
import mx.youteachtk.epsonrasimulator.runtime.data.FilePreservedVariableRepository
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import org.junit.Assert.*
import org.junit.Test

/** Exact user-visible fixture, run only on the isolated canonical simulator. */
class EpsonPersistentInventoryFixtureTest {
    private fun fixtureBytes(name: String = "UsbPersistentInventory.prg"): ByteArray = sequenceOf(
        java.io.File("../tools/protocol/examples/$name"),
        java.io.File("tools/protocol/examples/$name")
    ).first { it.isFile }.readBytes()

    @Test fun threeRunsRetainCounterResizeHistoryAndResetLocalArrays() {
        val runtime = AppRuntimeFactory.createDefault(mountSchoolGripper = true).runtime
        val files = EpsonProjectFileStore()
        val peer = Any()
        assertTrue(files.acquire(peer))
        assertTrue(files.commit(peer, "main.prg", fixtureBytes()))
        files.release(peer)
        val controller = EpsonSourceProgramController(runtime, files)
        assertTrue(controller.open())
        for (run in 1..3) {
            assertTrue("Start Run $run", controller.start(peer, "main", resetGlobals = true))
            var ticks = 0
            val jointSamples = mutableListOf<List<Double>>()
            while (runtime.state.taskState.tasks.values.single().status !in
                setOf(TaskStatus.FINISHED, TaskStatus.ABORTED) && ticks++ < 400) {
                runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
                assertNull("Run $run collision: ${runtime.state.collisionStop}", runtime.state.collisionStop)
                jointSamples.add(runtime.state.jointState.values.toList())
            }
            val task = runtime.state.taskState.tasks.values.single()
            assertEquals("Run $run: ${task.failureMessage}", TaskStatus.FINISHED, task.status)
            assertEquals("Run checks must pass", 60 + run, IoRuntime.outputByte(runtime.state.ioState, 9))
            val expected = if (run == 2) listOf(-25.0, -25.0, 45.0, -20.0, 35.0, 25.0)
                else listOf(35.0, -15.0, 25.0, 15.0, 20.0, -35.0)
            for (axis in expected.indices) {
                assertEquals("Run $run axis $axis", expected[axis], runtime.state.jointState.values[axis], 1e-6)
                assertTrue("Each axis must visibly move", jointSamples.maxOf { it[axis] } - jointSamples.minOf { it[axis] } > 5.0)
            }
            assertNull(runtime.state.motionOwner)
            assertNull(runtime.state.motion)
            assertNull(task.pendingMotionPlan)
        }
    }

    @Test fun preservedResizeOverBudgetAbortsAndRetainsTheOriginalCell() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val files = EpsonProjectFileStore()
        val peer = Any()
        val source = """
            Global Preserve Integer history(0)
            Function main
              history(0)=7
              Redim Preserve history(4000)
              Out 9,99
            Fend
            Function verify
              Out 9,history(0)
            Fend
        """.trimIndent()
        assertTrue(files.acquire(peer))
        assertTrue(files.commit(peer, "main.prg", source.toByteArray()))
        files.release(peer)
        val controller = EpsonSourceProgramController(runtime, files)
        assertTrue(controller.open())
        val before = runtime.state.jointState
        assertTrue(controller.start(peer, "main", resetGlobals = true))
        assertEquals(TaskStatus.ABORTED, runtime.state.taskState.tasks.values.single().status)
        assertEquals(0, IoRuntime.outputByte(runtime.state.ioState, 9))
        assertEquals(before, runtime.state.jointState)
        assertTrue(controller.start(peer, "verify", resetGlobals = true))
        assertEquals(TaskStatus.FINISHED, runtime.state.taskState.tasks.values.single().status)
        assertEquals(7, IoRuntime.outputByte(runtime.state.ioState, 9))
        assertNull(runtime.state.motionOwner)
    }

    @Test fun nativeNegativeFixtureAbortsBeforeFollowingMotionAndSuccessMarker() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val files = EpsonProjectFileStore()
        val peer = Any()
        assertTrue(files.acquire(peer))
        assertTrue(files.commit(peer, "main.prg", fixtureBytes("UsbPreservedAllocationGuard.prg")))
        files.release(peer)
        val controller = EpsonSourceProgramController(runtime, files)
        assertTrue(controller.open())
        val before = runtime.state.jointState
        assertTrue(controller.start(peer, "main", resetGlobals = true))
        val task = runtime.state.taskState.tasks.values.single()
        assertEquals(TaskStatus.ABORTED, task.status)
        assertEquals(2, IoRuntime.outputByte(runtime.state.ioState, 9))
        assertEquals(before, runtime.state.jointState)
        assertNull(runtime.state.motionOwner)
        assertNull(runtime.state.motion)
        assertNull(task.pendingMotionPlan)
    }

    @Test fun inventoryCounterAndResizedHistorySurviveNewRuntimeAndRepository() {
        val directory = kotlin.io.path.createTempDirectory("persistent-inventory").toFile()
        try {
            fun recreated(): Pair<SharedRuntime, EpsonSourceProgramController> {
                val runtime = AppRuntimeFactory.createDefault(mountSchoolGripper = true).runtime
                val repository = FilePreservedVariableRepository(directory)
                runtime.setPreservedCommitHandler { projectId, store -> repository.save(projectId, store) }
                val files = EpsonProjectFileStore()
                val uploader = Any()
                assertTrue(files.acquire(uploader))
                assertTrue(files.commit(uploader, "main.prg", fixtureBytes()))
                files.release(uploader)
                val controller = EpsonSourceProgramController(runtime, files, repository)
                assertTrue(controller.open())
                return runtime to controller
            }
            fun run(runtime: SharedRuntime, controller: EpsonSourceProgramController, expected: Int) {
                assertTrue(controller.start(Any(), "main", resetGlobals = true))
                var ticks = 0
                while (runtime.state.taskState.tasks.values.single().status !in
                    setOf(TaskStatus.FINISHED, TaskStatus.ABORTED) && ticks++ < 400) {
                    runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
                    assertNull(runtime.state.collisionStop)
                }
                val task = runtime.state.taskState.tasks.values.single()
                assertEquals(task.failureMessage, TaskStatus.FINISHED, task.status)
                assertEquals(expected, IoRuntime.outputByte(runtime.state.ioState, 9))
                assertNull(runtime.state.motionOwner)
                assertNull(task.pendingMotionPlan)
            }
            val (before, firstController) = recreated()
            run(before, firstController, 61)
            run(before, firstController, 62)
            assertTrue("Completed Preserve values must reach durable storage",
                java.io.File(directory, "current.snapshot").isFile)
            val (after, secondController) = recreated()
            assertNotSame(before, after)
            run(after, secondController, 63)
        } finally {
            directory.deleteRecursively()
        }
    }
}
