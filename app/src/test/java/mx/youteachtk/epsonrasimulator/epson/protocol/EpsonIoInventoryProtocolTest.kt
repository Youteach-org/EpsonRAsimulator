package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog
import mx.youteachtk.epsonrasimulator.runtime.io.IoLayout
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class EpsonIoInventoryProtocolTest {
    private fun protocol() = EpsonRobotConfigurationProtocol(12) {
        EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S)
    }
    private fun query(direction: Int, board: Int = 1, option: Long = 0) = EpsonFrame(
        1, 0, 0x220, option, 0,
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt((board shl 16) or direction).array())

    @Test fun standardVirtualIoInventoryAdvertisesTheCanonicalRange() {
        val protocol = protocol()
        val hardware = protocol.respond(EpsonFrame(1, 0, 0x88, 0, 0, ByteArray(4)))!!
        assertEquals(0x89L, hardware.opcode)
        assertEquals(1L, hardware.parameter)
        assertEquals(4, hardware.declaredLength)
        assertArrayEquals(ByteArray(4), hardware.payload) // StandardIO enum 0
        for (direction in 0..1) {
            val reply = protocol.respond(query(direction))
            assertNotNull("Native channel inventory must be supported", reply)
            assertEquals(0x221L, reply!!.opcode)
            assertEquals(0L, reply.parameter)
            assertEquals(12, reply.declaredLength)
            assertArrayEquals(ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(0).putInt(4096).putInt(0).array(), reply.payload)
        }
    }

    @Test fun unsupportedBoardsOptionsAndMalformedQueriesFailClosed() {
        val protocol = protocol()
        val valid = query(0)
        for (request in listOf(query(2), query(0, 0), query(0, 2), query(0, option = 2),
            valid.copy(declaredLength = 4), valid.copy(wireBody = ByteArray(5)),
            valid.copy(parameter = -1), valid.copy(parameter = 0x100000000))) {
            val reply = protocol.respond(request)
            assertNotNull(reply)
            assertEquals(0x66L, reply!!.opcode)
            assertEquals(4660L, reply.parameter)
        }
        assertEquals(0x66L, protocol.respond(EpsonFrame(1, 0, 0x88, 0, 0,
            byteArrayOf(1, 0, 0, 0)))!!.opcode)
    }

    @Test fun descriptorsRespectRestrictedAndAbsentNamespaces() {
        val layout = IoLayout(64..95, IntRange.EMPTY)
        val protocol = EpsonRobotConfigurationProtocol(12) {
            EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S,
                ioLayout = layout)
        }
        assertArrayEquals(ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(64).putInt(32).putInt(0).array(), protocol.respond(query(0))!!.payload)
        assertArrayEquals(ByteArray(12), protocol.respond(query(1))!!.payload)
        val runtime = mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory.createDefault().runtime
        val io = runtimeIoProtocol(12, runtime, layout)
        assertEquals(0x213L, io.respond(EpsonFrame(1, 0, 0x212, (64L shl 16) or 2, 0, ByteArray(4)))!!.opcode)
        assertEquals(0x66L, io.respond(EpsonFrame(1, 0, 0x212, (63L shl 16) or 2, 0, ByteArray(4)))!!.opcode)
        assertEquals(0x66L, io.respond(EpsonFrame(1, 0, 0x212, 5, 0, ByteArray(4)))!!.opcode)
        val absent = EpsonRobotConfigurationProtocol(12) {
            EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S,
                ioLayout = IoLayout(IntRange.EMPTY, IntRange.EMPTY))
        }
        val reply = absent.respond(EpsonFrame(1, 0, 0x88, 0, 0, ByteArray(4)))!!
        assertEquals(0L, reply.parameter)
        assertEquals(0, reply.declaredLength)
        assertThrows(IllegalArgumentException::class.java) {
            EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S,
                ioLayout = IoLayout(0..4096, IntRange.EMPTY))
        }
    }
}
