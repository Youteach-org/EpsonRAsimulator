package mx.youteachtk.epsonrasimulator.epson.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class EpsonPositionSchemaTest {
    private fun query(mode: Int = 0): EpsonFrame {
        val body = ByteBuffer.allocate(42).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(2).putShort(3).putShort(4).putShort(5).putShort(mode.toShort()).array()
        return EpsonFrame(1, 0, 0x228, 0, 42, body)
    }
    private fun reply(): EpsonFrame {
        val body = ByteBuffer.allocate(152).order(ByteOrder.LITTLE_ENDIAN)
        repeat(19) { body.putDouble(it.toDouble()) }
        return EpsonFrame(1, 123, 0x229, 0, 152, body.array())
    }

    @Test fun requestUsesObservedFieldOrderAndDoesNotInterpretOpaqueTail() {
        val request = query()
        request.wireBody.fill(0xa5.toByte(), 10)
        val decoded = EpsonPositionQuery.decode(request)
        assertEquals(2, decoded.robot)
        assertEquals(3, decoded.arm)
        assertEquals(4, decoded.tool)
        assertEquals(5, decoded.local)
        assertEquals(EpsonPositionMode.CARTESIAN, decoded.mode)
        assertArrayEquals(ByteArray(32) { 0xa5.toByte() }, decoded.opaqueTail)
        request.wireBody[10] = 0
        assertEquals(0xa5.toByte(), decoded.opaqueTail[0])
    }

    @Test fun mapsCartesianConfigurationUsingObservedConsumerIndexOrder() {
        val result = EpsonPositionReply.decode(EpsonPositionQuery.decode(query()), reply())
        assertEquals(CartesianPose(0.0, 1.0, 2.0, 3.0, 4.0, 5.0), result.cartesianOrNull())
        assertNull(result.jointAnglesOrNull())
        val config = result.cartesianConfigurationOrNull()!!
        assertEquals(listOf(9.0, 10.0, 11.0), listOf(config.handCode, config.elbowCode, config.wristCode))
        assertEquals(listOf(15.0, 14.0, 13.0, 12.0), listOf(config.j1Flag, config.j2Flag, config.j4Flag, config.j6Flag))
        assertEquals(16.0, config.j1Angle, 0.0)
        assertEquals(17.0, config.j4Angle, 0.0)
        assertEquals(18.0, result.uninterpretedLastValue, 0.0)
    }

    @Test fun jointAndPulseRepliesAreNeverMislabelledAsCartesian() {
        val joints = EpsonPositionReply.decode(EpsonPositionQuery.decode(query(1)), reply())
        assertEquals(listOf(0.0, 1.0, 2.0, 3.0, 4.0, 5.0), joints.jointAnglesOrNull())
        assertNull(joints.cartesianOrNull())
        assertNull(joints.cartesianConfigurationOrNull())
        val pulses = EpsonPositionReply.decode(EpsonPositionQuery.decode(query(2)), reply())
        assertEquals((0..8).map(Int::toDouble), pulses.pulsesOrNull())
        assertNull(pulses.cartesianOrNull())
        assertNull(pulses.jointAnglesOrNull())
    }

    @Test fun rejectsUnverifiedShapesModesAndNonFiniteValues() {
        fun invalid(block: () -> Unit) { try { block(); fail("must reject") } catch (_: IllegalArgumentException) {} }
        invalid { EpsonPositionQuery.decode(query(3)) }
        invalid { EpsonPositionQuery.decode(query().copy(declaredLength = 10)) }
        invalid { EpsonPositionQuery.decode(query().copy(opcode = 0x22a)) }
        val q = EpsonPositionQuery.decode(query())
        invalid { EpsonPositionReply.decode(q, reply().copy(opcode = 0x66)) }
        invalid { EpsonPositionReply.decode(q, reply().copy(declaredLength = 48)) }
        val bad = reply()
        ByteBuffer.wrap(bad.wireBody).order(ByteOrder.LITTLE_ENDIAN).putDouble(Double.NaN)
        invalid { EpsonPositionReply.decode(q, bad) }
    }
}
