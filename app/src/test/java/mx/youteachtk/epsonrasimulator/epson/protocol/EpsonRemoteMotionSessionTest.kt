package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import org.junit.Assert.*
import org.junit.Test

class EpsonRemoteMotionSessionTest {
    @Test fun ioMutationsWaitForOwnerThreadAndAreDiscardedOnClose() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonJointMotionController(runtime)
        val queued = mutableListOf<() -> Unit>()
        val emitted = mutableListOf<EpsonFrame>()
        val base = EpsonSimulationProtocol(12)
        val session = EpsonRemoteMotionSession(base, EpsonCommandProtocol(base), controller,
            { queued += it }, { emitted += it }, { fail("Unexpected abort") },
            io = runtimeIoProtocol(12, runtime))
        val address = mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress(73)
        fun output() = mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime.output(runtime.state.ioState, address)
        val on = EpsonFrame(1, 0, 0x216, (73L shl 16) or 0x501, 0,
            byteArrayOf(0, 0, 0, 0x80.toByte()))
        try {
            session.receive(on)
            assertFalse(output())
            assertTrue(emitted.isEmpty())
            queued.removeAt(0).invoke()
            assertTrue(output())
            assertEquals(0x65L, emitted.single().opcode)
            session.receive(on.copy(wireBody = ByteArray(4)))
            session.close()
            queued.toList().forEach { it() }
            assertTrue(output()) // Queued Off was cancelled; close does not reset I/O.
            assertEquals(1, emitted.size)
            session.receive(on.copy(wireBody = ByteArray(4)))
            assertEquals(1, emitted.size)
        } finally { session.close(); controller.close() }
    }

    @Test fun heartbeatRepliesWhileRuntimeQueueIsBlockedWithoutExecutingQueuedMotion() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonJointMotionController(runtime)
        val queued = mutableListOf<() -> Unit>()
        val emitted = mutableListOf<EpsonFrame>()
        val base = EpsonSimulationProtocol(12)
        val session = EpsonRemoteMotionSession(base, EpsonCommandProtocol(base), controller,
            { queued += it }, { emitted += it }, { fail("Unexpected abort") })
        try {
            val before = runtime.state
            session.receive(command("Go JA(20,-20,30,25,15,40)"))
            val heartbeat = EpsonFrame(0, 0, 0x10, 1, 0, byteArrayOf(42, 0, 0, 0))
            session.receive(heartbeat)
            assertEquals(1, queued.size)
            assertEquals(1, emitted.size)
            assertEquals(0x10L, emitted.single().opcode)
            assertEquals(2L, emitted.single().parameter)
            assertArrayEquals(heartbeat.wireBody, emitted.single().wireBody)
            assertEquals(before, runtime.state)
            session.receive(heartbeat.copy(parameter = 4))
            assertEquals(1, queued.size)
            assertEquals(1, emitted.size)
            session.close()
            queued.toList().forEach { it() }
            assertEquals(before.jointState, runtime.state.jointState)
            assertNull(runtime.state.motionOwner)
            session.receive(heartbeat)
            assertEquals(1, emitted.size)
        } finally { session.close(); controller.close() }
    }

    @Test fun malformedHeartbeatsAndStateQueriesStillUseOwnerThread() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonJointMotionController(runtime)
        val queued = mutableListOf<() -> Unit>()
        val emitted = mutableListOf<EpsonFrame>()
        val base = EpsonSimulationProtocol(12)
        val session = EpsonRemoteMotionSession(base, EpsonCommandProtocol(base), controller,
            { queued += it }, { emitted += it }, { fail("Unexpected abort") })
        try {
            val heartbeat = EpsonFrame(0, 0, 0x10, 1, 0, ByteArray(4))
            val frames = listOf(heartbeat.copy(fieldA = 1), heartbeat.copy(parameter = 2),
                heartbeat.copy(declaredLength = 1), heartbeat.copy(wireBody = ByteArray(3)),
                heartbeat.copy(opcode = 0x70))
            frames.forEach(session::receive)
            assertEquals(frames.size, queued.size)
            assertTrue(emitted.isEmpty())
            queued.toList().forEach { it() }
            assertEquals(frames.size, emitted.size)
            frames.zip(emitted).forEach { (request, response) ->
                val expected = requireNotNull(base.respond(request))
                assertEquals(expected.opcode, response.opcode)
                assertEquals(expected.parameter, response.parameter)
                assertArrayEquals(expected.wireBody, response.wireBody)
            }
        } finally { session.close(); controller.close() }
    }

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
