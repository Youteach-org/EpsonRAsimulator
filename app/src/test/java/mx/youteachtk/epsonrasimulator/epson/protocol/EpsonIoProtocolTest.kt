package mx.youteachtk.epsonrasimulator.epson.protocol

import org.junit.Assert.*
import org.junit.Test

class EpsonIoProtocolTest {
    private val inputs = mutableMapOf<Int, Boolean>()
    private val outputs = mutableMapOf<Int, Boolean>()
    private var writes = 0
    private fun protocol() = EpsonIoProtocol(123,
        { inputs[it] ?: false }, { outputs[it] ?: false },
        { address, value -> writes++; inputs[address] = value; true },
        { address, value -> writes++; outputs[address] = value; true })
    private fun read(address: Int, selector: Long) = EpsonFrame(7, 0, 0x212,
        (address.toLong() shl 16) or selector, 0, ByteArray(4))
    private fun write(address: Int, selector: Long, value: Boolean) =
        read(address, selector).copy(opcode = 0x216,
            wireBody = byteArrayOf(0, 0, 0, if (value) 0x80.toByte() else 0))

    @Test fun nativeReadAndWriteShapesPreserveInputOutputNamespaces() {
        val protocol = protocol()
        for (address in listOf(0, 7, 8, 4095)) {
            for (value in listOf(true, false)) {
                val ack = protocol.respond(write(address, 0x501, value))!!
                assertEquals(0x65L, ack.opcode)
                assertEquals(7, ack.fieldA)
                assertEquals(123, ack.fieldB)
                assertArrayEquals(byteArrayOf(0x16, 2, 0, 0), ack.wireBody)
                val output = protocol.respond(read(address, 5))!!
                assertEquals(0x213L, output.opcode)
                assertEquals(0L, output.parameter)
                assertEquals(0, output.declaredLength)
                assertArrayEquals(byteArrayOf(if (value) 1 else 0, 0, 0, 0), output.wireBody)
                assertArrayEquals(ByteArray(4), protocol.respond(read(address, 2))!!.wireBody)
            }
            assertEquals(0x65L, protocol.respond(write(address, 0x201, true))!!.opcode)
            assertArrayEquals(byteArrayOf(1, 0, 0, 0), protocol.respond(read(address, 2))!!.wireBody)
            assertArrayEquals(ByteArray(4), protocol.respond(read(address, 5))!!.wireBody)
        }
    }

    @Test fun malformedAndUnverifiedRequestsNeverMutateState() {
        val protocol = protocol()
        val valid = write(0, 0x501, true)
        for (request in listOf(valid.copy(declaredLength = 4),
            valid.copy(wireBody = byteArrayOf(1, 0, 0, 0)),
            valid.copy(wireBody = ByteArray(5)),
            valid.copy(parameter = 0x502), write(4096, 0x501, true),
            valid.copy(parameter = -1), valid.copy(parameter = 0x100000501),
            read(0, 3), read(0, 2).copy(wireBody = byteArrayOf(1, 0, 0, 0)))) {
            assertEquals(0x66L, protocol.respond(request)!!.opcode)
        }
        assertEquals(0, writes)
        assertNull(protocol.respond(valid.copy(opcode = 0x218)))
    }

    @Test fun unavailableOrRejectedRuntimeChangesAreNotAcknowledged() {
        val protocol = EpsonIoProtocol(1, { null }, { null }, { _, _ -> false }, { _, _ -> false })
        for (request in listOf(read(0, 2), read(0, 5), write(0, 0x201, true), write(0, 0x501, true))) {
            val response = protocol.respond(request)!!
            assertEquals(0x66L, response.opcode)
            assertEquals(4660L, response.parameter)
        }
    }
    @Test fun unavailableBatchSnapshotDoesNotFallBackToSeparateBitReads() {
        var reads = 0
        val protocol = EpsonIoProtocol(1, { reads++; false }, { reads++; false },
            { _, _ -> false }, { _, _ -> false })
        val reply = protocol.respond(EpsonFrame(1, 0, 0x214, 0x201, 0, ByteArray(4)))
        assertNotNull(reply)
        assertEquals(0x66L, reply!!.opcode)
        assertEquals(0, reads)
    }

    @Test fun wrongSizedBatchSnapshotsAreRejectedWithoutPartialReplies() {
        for (bytes in listOf(ByteArray(1), ByteArray(3))) {
            val protocol = EpsonIoProtocol(1, { false }, { false },
                { _, _ -> false }, { _, _ -> false }, { _, _, _ -> bytes })
            assertEquals(0x66L, protocol.respond(EpsonFrame(1, 0, 0x214, 0x202, 0, ByteArray(4)))!!.opcode)
        }
    }

}
