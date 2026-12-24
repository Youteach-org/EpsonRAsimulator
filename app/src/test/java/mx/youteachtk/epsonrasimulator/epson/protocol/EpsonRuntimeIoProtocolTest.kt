package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.*
import mx.youteachtk.epsonrasimulator.runtime.training.*
import org.junit.Assert.*
import org.junit.Test

class EpsonRuntimeIoProtocolTest {
    private fun read(address: Int, input: Boolean) = EpsonFrame(1, 0, 0x212,
        (address.toLong() shl 16) or if (input) 2 else 5, 0, ByteArray(4))
    private fun write(address: Int, input: Boolean, value: Boolean) = EpsonFrame(1, 0, 0x216,
        (address.toLong() shl 16) or if (input) 0x201 else 0x501, 0,
        byteArrayOf(0, 0, 0, if (value) 0x80.toByte() else 0))

    @Test fun readsLiveStateAndWritesCanonicalGripperOutput() {
        val runtime = AppRuntimeFactory.createDefault(mountSchoolGripper = true).runtime
        val protocol = runtimeIoProtocol(12, runtime)
        runtime.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(7), true))
        assertArrayEquals(byteArrayOf(1, 0, 0, 0), protocol.respond(read(7, true))!!.wireBody)
        assertEquals(0x65L, protocol.respond(write(8, true, true))!!.opcode)
        assertTrue(IoRuntime.input(runtime.state.ioState, DigitalIoAddress(8)))
        assertFalse(runtime.state.clockState.running)
        assertEquals(0x65L, protocol.respond(write(0, false, true))!!.opcode)
        assertTrue(runtime.state.clockState.running)
        assertTrue(IoRuntime.output(runtime.state.ioState, DigitalIoAddress(0)))
        val tool = requireNotNull(runtime.state.toolState.activeToolId)
        val before = runtime.state.toolState.gripperStates.getValue(tool).openingWidthMm
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
        assertTrue(runtime.state.toolState.gripperStates.getValue(tool).openingWidthMm < before)
        assertEquals(0x65L, protocol.respond(write(0, false, false))!!.opcode)
        assertFalse(IoRuntime.output(runtime.state.ioState, DigitalIoAddress(0)))
    }

    @Test fun layoutRestrictionsRejectBeforeMutation() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val protocol = runtimeIoProtocol(12, runtime, IoLayout(0..7, 0..3))
        val before = runtime.state
        for (request in listOf(read(8, true), read(4, false), write(8, true, true), write(4, false, true))) {
            assertEquals(0x66L, protocol.respond(request)!!.opcode)
            assertEquals(before, runtime.state)
        }
        assertThrows(IllegalArgumentException::class.java) {
            runtimeIoProtocol(12, runtime, IoLayout(0..4096, 0..3))
        }
    }

    @Test fun sensorOwnedInputsAndTaskOwnedGripperRejectWithoutFalseAck() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        runtime.dispatch(RuntimeCommand.ConfigureTrainingCell(SchoolGripper.config()))
        val protocol = runtimeIoProtocol(12, runtime)
        val before = runtime.state
        assertArrayEquals(byteArrayOf(1, 0, 0, 0), protocol.respond(read(64, true))!!.wireBody)
        assertEquals(0x66L, protocol.respond(write(64, true, false))!!.opcode)
        assertEquals(before, runtime.state)
        assertFalse(runtime.state.clockState.running)
        runtime.dispatch(RuntimeCommand.StartTask(TrainingSequence.TASK_ID))
        val running = runtime.state
        assertEquals(0x66L, protocol.respond(write(0, false, true))!!.opcode)
        assertEquals(running, runtime.state)
    }
}
