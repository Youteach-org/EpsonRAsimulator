package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.*
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class EpsonAllIoProtocolTest {
    private fun query(selector: Long = 2) = EpsonFrame(9, 0, 0x21e, selector, 0, ByteArray(4))

    @Test fun monitorSnapshotPacksCanonicalNamespacesAndTheirActualSizes() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        for (bit in listOf(0, 31, 32, 4095))
            runtime.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(bit), true))
        runtime.dispatch(RuntimeCommand.SetDigitalOutput(DigitalIoAddress(9), true))
        val before = runtime.state
        val response = runtimeIoProtocol(123, runtime).respond(query())
        assertNotNull("Monitor snapshot must be recognized", response)
        assertEquals(0x21fL, response!!.opcode)
        assertEquals(9, response.fieldA)
        assertEquals(123, response.fieldB)
        assertEquals(0x02000200L, response.parameter)
        assertEquals(1024, response.declaredLength)
        val words = ByteBuffer.wrap(response.payload).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x80000001.toInt(), words.getInt(0))
        assertEquals(1, words.getInt(4))
        assertEquals(Int.MIN_VALUE, words.getInt(508))
        assertEquals(512, words.getInt(512))
        assertEquals(0, words.getInt(1020))
        assertEquals(before, runtime.state)
    }

    @Test fun asymmetricLayoutsExposeOnlyCompleteAvailableDwords() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val response = runtimeIoProtocol(1, runtime, IoLayout(0..31, 0..63)).respond(query())
        assertNotNull(response)
        assertEquals(0x00040008L, response!!.parameter)
        assertEquals(12, response.declaredLength)
        assertArrayEquals(ByteArray(12), response.payload)
        for (layout in listOf(IoLayout(0..7, 0..31), IoLayout(32..63, 0..31))) {
            assertEquals(0x66L, runtimeIoProtocol(1, runtime, layout).respond(query())!!.opcode)
        }
    }

    @Test fun memoryInventoryIsEmptyNotAnInventedZeroFilledMemoryBank() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val response = runtimeIoProtocol(1, runtime).respond(query(1))
        assertNotNull(response)
        assertEquals(0x21fL, response!!.opcode)
        assertEquals(0L, response.parameter)
        assertEquals(0, response.declaredLength)
        assertArrayEquals(ByteArray(4), response.wireBody)
    }

    @Test fun malformedSnapshotQueriesNeverMutateRuntime() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val before = runtime.state
        val protocol = runtimeIoProtocol(1, runtime)
        for (request in listOf(query(0), query(3), query(-1), query(0x100000002),
            query().copy(declaredLength=1), query().copy(wireBody=ByteArray(5)),
            query().copy(wireBody=byteArrayOf(1,0,0,0)))) {
            val response = protocol.respond(request)
            assertNotNull(response)
            assertEquals(0x66L, response!!.opcode)
        }
        assertEquals(before, runtime.state)
    }
}
