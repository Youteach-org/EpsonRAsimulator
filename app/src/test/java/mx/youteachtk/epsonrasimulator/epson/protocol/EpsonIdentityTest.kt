package mx.youteachtk.epsonrasimulator.epson.protocol

import org.junit.Assert.*
import org.junit.Test

class EpsonIdentityTest {
    private fun query(op: Long) = EpsonFrame(3, 777, op, 0, 0, ByteArray(4))

    @Test fun simulatorReportsItsOwnIdentityAndSingleRobot() {
        val protocol = EpsonSimulationProtocol(123)
        val name = protocol.respond(query(0x73))!!
        val serial = protocol.respond(query(0x78))!!
        val count = protocol.respond(query(0xfb))!!
        assertEquals(0x74L, name.opcode)
        assertEquals("Epson RA Simulator\u0000", name.payload.toString(Charsets.US_ASCII))
        assertEquals(0x79L, serial.opcode)
        assertEquals("RA-SIM-0001\u0000", serial.payload.toString(Charsets.US_ASCII))
        assertEquals(0xfcL, count.opcode)
        assertEquals(1L, count.parameter)
        assertEquals(0, count.declaredLength)
        for (reply in listOf(name, serial, count)) {
            assertEquals(3, reply.fieldA)
            assertEquals(123, reply.fieldB)
            EpsonFrameCodec.encode(reply)
        }
    }

    @Test fun providerChangesAreReportedWithoutCapturedConstants() {
        var identity = EpsonSimulationIdentity("RA A", "SIM-A", 1)
        val protocol = EpsonSimulationProtocol(1, identity = { identity })
        assertEquals("RA A\u0000", protocol.respond(query(0x73))!!.payload.toString(Charsets.US_ASCII))
        identity = EpsonSimulationIdentity("RA B", "SIM-B", 0)
        assertEquals("RA B\u0000", protocol.respond(query(0x73))!!.payload.toString(Charsets.US_ASCII))
        assertEquals(0L, protocol.respond(query(0xfb))!!.parameter)
    }

    @Test fun unknownSelectorsBodiesAndInvalidIdentityDoNotClaimSuccess() {
        val protocol = EpsonSimulationProtocol(1)
        for (op in listOf(0x73L, 0x78L, 0xfbL)) {
            assertEquals(0x66L, protocol.respond(query(op).copy(parameter = 99))!!.opcode)
            assertEquals(0x66L, protocol.respond(query(op).copy(declaredLength = 1))!!.opcode)
        }
        val invalid = EpsonSimulationProtocol(1, identity = { EpsonSimulationIdentity("bad\u0000name", "SIM", 1) })
        try { invalid.respond(query(0x73)); fail("invalid identity") } catch (_: IllegalArgumentException) {}
    }
}
