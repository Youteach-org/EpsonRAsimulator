package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import org.junit.Assert.*
import org.junit.Test

class EpsonRemoteMotionSessionTest {
    @Test fun guiMotionCompletesOnlyWhenRuntimeReachesItsTarget() {
        val runtime=AppRuntimeFactory.createDefault().runtime
        val controller=EpsonJointMotionController(runtime)
        val frames=mutableListOf<EpsonFrame>()
        val base=EpsonSimulationProtocol(12)
        val session=EpsonRemoteMotionSession(base,EpsonCommandProtocol(base),controller,
            { it() },{ frames+=it },{ fail("Unexpected abort") })
        try {
            session.receive(command("Go JA(20,-20,30,25,15,40)").copy(opcode=0x2bc))
            assertEquals(listOf(0x2dbL,0x2c0L),frames.map { it.opcode })
            assertArrayEquals(byteArrayOf(0xbc.toByte(),2,0,0),frames[1].wireBody)
            assertEquals(List(6) { 0.0 },runtime.state.jointState.values)
            runtime.dispatch(RuntimeCommand.AdvanceSimulation(120_000))
            assertEquals(listOf(20.0,-20.0,30.0,25.0,15.0,40.0),runtime.state.jointState.values)
            assertEquals(listOf(0x2f1L,0x2dcL),frames.takeLast(2).map { it.opcode })
        } finally { session.close();controller.close() }
    }
    @Test fun queuedRequestsAreBoundedWhenRuntimeThreadIsBusy() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonJointMotionController(runtime)
        val queued = mutableListOf<() -> Unit>()
        var aborted = false
        val base = EpsonSimulationProtocol(12)
        val session = EpsonRemoteMotionSession(base, EpsonCommandProtocol(base), controller,
            { queued += it }, {}, { aborted = true })
        repeat(100) { session.receive(command("Go JA(1,2,3,4,5,6)")) }
        assertTrue(aborted)
        assertTrue(queued.size <= 32)
        session.close()
        queued.toList().forEach { it() }
        assertNull(runtime.state.motionOwner)
        controller.close()
    }
    @Test fun rejectsUnknownFlagsInvalidTargetsAndExpressionsWithoutMutation() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonJointMotionController(runtime)
        val frames = mutableListOf<EpsonFrame>()
        val base = EpsonSimulationProtocol(12)
        val session = EpsonRemoteMotionSession(base, EpsonCommandProtocol(base), controller,
            { it() }, { frames += it }, {})
        val before = runtime.state
        for (text in listOf("Go JA(1,2,3)", "Go JA(9999,0,0,0,0,0)",
                "Go JA(1+2,2,3,4,5,6)", "Go JA(NaN,2,3,4,5,6)",
                "Go JA(1,2,3,4,5,6); Home", "Move JA(1,2,3,4,5,6)")) {
            session.receive(command(text))
            assertEquals(0x66L, frames.last().opcode)
            assertEquals(before, runtime.state)
        }
        session.receive(command("Go JA(1,2,3,4,5,6)").copy(parameter = 2))
        assertEquals(0x66L, frames.last().opcode)
        assertEquals(before, runtime.state)
        session.close(); controller.close()
    }
    private fun command(text: String): EpsonFrame {
        val bytes = (text + '\u0000').toByteArray(Charsets.US_ASCII)
        return EpsonFrame(1, 0, 0x2c8, 1, bytes.size, bytes.copyOf(maxOf(4, bytes.size)))
    }

    @Test fun acceptsMotionButCompletesOnlyAfterSharedRuntimeReachesTarget() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonJointMotionController(runtime)
        val frames = mutableListOf<EpsonFrame>()
        var aborted = false
        val base = EpsonSimulationProtocol(12)
        val session = EpsonRemoteMotionSession(base, EpsonCommandProtocol(base), controller,
            { it() }, { frames += it }, { aborted = true })
        session.receive(command("Go JA(20,-20,30,25,15,40)"))
        assertEquals(listOf(0x2dbL, 0x2c0L), frames.map { it.opcode })
        assertEquals(List(6) { 0.0 }, runtime.state.jointState.values)
        // The receiver remains available while the motion is running.
        session.receive(EpsonFrame(0, 0, 0x10, 1, 0, byteArrayOf(9,0,0,0)))
        assertEquals(0x10L, frames.last().opcode)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(120_000))
        assertEquals(listOf(0x2f1L, 0x2dcL), frames.takeLast(2).map { it.opcode })
        assertEquals(listOf(20.0,-20.0,30.0,25.0,15.0,40.0), runtime.state.jointState.values)
        assertFalse(aborted)
        session.close(); controller.close()
    }

    @Test fun malformedOrQueuedAfterDisconnectCannotMove() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonJointMotionController(runtime)
        val frames = mutableListOf<EpsonFrame>()
        val queued = mutableListOf<() -> Unit>()
        val base = EpsonSimulationProtocol(12)
        val session = EpsonRemoteMotionSession(base, EpsonCommandProtocol(base), controller,
            { queued += it }, { frames += it }, {})
        session.receive(command("Go JA(20,-20,30,25,15,40)"))
        session.close()
        queued.toList().forEach { it() }
        assertNull(runtime.state.motionOwner)
        assertTrue(frames.isEmpty())
        controller.close()
    }

    @Test fun pausedMotionClosesSessionWithoutSuccessfulCompletion() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonJointMotionController(runtime)
        val frames = mutableListOf<EpsonFrame>()
        var aborted = false
        val base = EpsonSimulationProtocol(12)
        val session = EpsonRemoteMotionSession(base, EpsonCommandProtocol(base), controller,
            { it() }, { frames += it }, { aborted = true })
        session.receive(command("Go JA(20,-20,30,25,15,40)"))
        runtime.dispatch(RuntimeCommand.PauseTask(requireNotNull(runtime.state.motionOwner)))
        assertTrue(aborted)
        assertFalse(frames.any { it.opcode == 0x2f1L })
        session.close(); controller.close()
    }
}
