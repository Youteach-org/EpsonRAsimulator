package mx.youteachtk.epsonrasimulator.epson.protocol

import org.junit.Assert.*
import org.junit.Test

class EpsonKeepaliveTest {
    private fun request(body: ByteArray = ByteArray(4)) = EpsonFrame(0, 9, 0x10, 1, 0, body)

    @Test fun probeEchoesUnsignedTimestampInsteadOfCommandAcknowledgement() {
        val protocol = EpsonSimulationProtocol(123, clockMillis = { 1 })
        val input = byteArrayOf(1, 0, 0x80.toByte(), 0xff.toByte())
        val reply = protocol.respond(request(input))!!
        assertEquals(0x10L, reply.opcode)
        assertEquals(2L, reply.parameter)
        assertEquals(0, reply.fieldA)
        assertEquals(123, reply.fieldB)
        assertArrayEquals(input, reply.wireBody)
        input[0] = 7
        assertEquals(1.toByte(), reply.wireBody[0])
    }

    @Test fun zeroTimestampUsesOwnMonotonicClockWithUnsignedWrap() {
        val protocol = EpsonSimulationProtocol(123, clockMillis = { 0x100000042L })
        val reply = protocol.respond(request())!!
        assertArrayEquals(byteArrayOf(0x42, 0, 0, 0), reply.wireBody)
        assertEquals(0, reply.declaredLength)
        assertEquals(20, EpsonFrameCodec.encode(reply).size)
    }

    @Test fun onlyObservedProbeAndKeepaliveShapesAreAccepted() {
        val protocol = EpsonSimulationProtocol(123)
        assertNull(protocol.respond(request().copy(parameter = 4)))
        for (frame in listOf(request().copy(fieldA = 1), request().copy(declaredLength = 4),
            request(ByteArray(3)), request().copy(parameter = 99))) {
            assertEquals(0x66L, protocol.respond(frame)!!.opcode)
        }
    }
}
