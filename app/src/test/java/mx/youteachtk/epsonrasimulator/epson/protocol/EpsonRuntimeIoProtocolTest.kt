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
    private fun batch(port: Int, count: Int, input: Boolean) = EpsonFrame(1, 0, 0x214,
        (port.toLong() shl 16) or (if (input) 0x200 else 0x500).toLong() or count.toLong(),
        0, ByteArray(4))

    @Test fun nativeBatchReadsReturnCanonicalBytesAndExactRequestedCount() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val protocol = runtimeIoProtocol(12, runtime)
        for (bit in listOf(0, 7, 8, 15, 4095))
            runtime.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(bit), true))
        runtime.dispatch(RuntimeCommand.SetDigitalOutput(DigitalIoAddress(9), true))
        val before = runtime.state
        val first = protocol.respond(batch(0, 2, true))
        assertNotNull("Native batch read must be recognized", first)
        assertEquals(0x215L, first!!.opcode)
        assertEquals(2L, first.parameter)
        assertEquals(2, first.declaredLength)
        assertArrayEquals(byteArrayOf(0x81.toByte(), 0x81.toByte(), 0, 0), first.wireBody)
        assertArrayEquals(byteArrayOf(2, 0, 0, 0), protocol.respond(batch(1, 1, false))!!.wireBody)
        assertArrayEquals(byteArrayOf(0x80.toByte(), 0, 0, 0), protocol.respond(batch(511, 1, true))!!.wireBody)
        val eight = protocol.respond(batch(0, 8, true))!!
        assertEquals(8, eight.wireBody.size)
        assertEquals(8L, eight.parameter)
        assertArrayEquals(byteArrayOf(0x81.toByte(), 0x81.toByte(), 0, 0, 0, 0, 0, 0), eight.wireBody)
        val maximum = protocol.respond(batch(257, 255, true))!!
        assertEquals(255, maximum.declaredLength)
        assertEquals(255L, maximum.parameter)
        assertEquals(0x80.toByte(), maximum.wireBody.last())
        assertEquals(before, runtime.state)
    }

    @Test fun malformedBatchRangesAndPartialLayoutsRejectWithoutMutation() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val protocol = runtimeIoProtocol(12, runtime)
        val before = runtime.state
        val valid = batch(0, 1, true)
        for (request in listOf(batch(0, 0, true), batch(511, 2, true), batch(512, 1, true),
            valid.copy(parameter = 0x301), valid.copy(declaredLength = 1),
            valid.copy(wireBody = byteArrayOf(1, 0, 0, 0)), valid.copy(wireBody = ByteArray(5)),
            valid.copy(parameter = -1), valid.copy(parameter = 0x100000201))) {
            val reply = protocol.respond(request)
            assertNotNull(reply)
            assertEquals(0x66L, reply!!.opcode)
            assertEquals(4660L, reply.parameter)
        }
        val restricted = runtimeIoProtocol(12, runtime, IoLayout(0..7, 0..3))
        assertEquals(0x215L, restricted.respond(batch(0, 1, true))!!.opcode)
        assertEquals(0x66L, restricted.respond(batch(0, 2, true))!!.opcode)
        assertEquals(0x66L, restricted.respond(batch(0, 1, false))!!.opcode)
        assertEquals(before, runtime.state)
    }

}
