package mx.youteachtk.epsonrasimulator.epson.protocol

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class EpsonControllerStateProtocolTest {
    private fun query() = EpsonFrame(2, 0, 0x1f4, 511, 0, ByteArray(4))

    @Test fun selectingExistingProgramModeIsIdempotentAndPreservesCollision() {
        val protocol=EpsonControllerStateProtocol(123) { EpsonControllerStateSnapshot(true) }
        val request=EpsonFrame(2,0,0x199,4,1,ByteArray(4))
        repeat(2) {
            val reply=protocol.respond(request)
            assertNotNull(reply)
            assertEquals(0x65L,reply!!.opcode)
            assertEquals(0L,reply.parameter)
            assertArrayEquals(byteArrayOf(0x99.toByte(),1,0,0),reply.wireBody)
        }
        val state=ByteBuffer.wrap(protocol.respond(query())!!.payload).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(3,state.getShort(8).toInt())
        assertEquals(4660,state.getShort(22).toInt())
        for (bad in listOf(request.copy(parameter=3),request.copy(declaredLength=0),
                request.copy(wireBody=byteArrayOf(1,0,0,0)),request.copy(wireBody=byteArrayOf())))
            assertEquals(0x66L,protocol.respond(bad)!!.opcode)
        assertEquals(0x66L,EpsonControllerStateProtocol(123) { null }.respond(request)!!.opcode)
    }

    @Test fun stateReportsOnlyKnownFieldsAndTracksCollisionWithoutClearingIt() {
        var stopped = false
        val protocol = EpsonControllerStateProtocol(123) { EpsonControllerStateSnapshot(stopped) }
        fun state(): ByteBuffer {
            val reply = protocol.respond(query())!!
            assertEquals(0x1f5L, reply.opcode)
            assertEquals(511L, reply.parameter)
            assertEquals(2, reply.fieldA)
            assertEquals(123, reply.fieldB)
            assertEquals(32, reply.declaredLength)
            return ByteBuffer.wrap(reply.payload).order(ByteOrder.LITTLE_ENDIAN)
        }
        val idle = state()
        assertEquals(0x08, idle.getInt(0)) // valid Program mode only
        assertEquals(3, idle.getShort(8).toInt())
        assertEquals(0, idle.getShort(22).toInt())
        // No claims about controller phase, TP, motors, power, calibration or home.
        for (offset in listOf(4, 10, 12, 14, 16, 18, 20)) assertEquals(0, idle.getShort(offset).toInt())
        stopped = true
        val blocked = state()
        assertEquals(4660, blocked.getShort(22).toInt()) // own simulation diagnostic
        assertEquals(1, blocked.get(28).toInt())
        assertTrue(stopped)
        stopped = false
        assertEquals(0, state().getShort(22).toInt())
    }

    @Test fun malformedUnknownMaskAndMissingRuntimeDoNotProduceSuccess() {
        val available = EpsonControllerStateProtocol(1) { EpsonControllerStateSnapshot(false) }
        for (frame in listOf(query().copy(parameter=0), query().copy(parameter=1023),
                query().copy(declaredLength=1), query().copy(wireBody=byteArrayOf()))) {
            assertEquals(0x66L, available.respond(frame)!!.opcode)
        }
        assertEquals(0x66L, EpsonControllerStateProtocol(1) { null }.respond(query())!!.opcode)
        assertNull(available.respond(query().copy(opcode=0xdead)))
    }
}
