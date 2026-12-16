package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.ByteArrayInputStream
import java.io.EOFException
import java.io.FilterInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class EpsonFrameCodecTest {
    private fun frame() = EpsonFrame(2, 17, 0x70, 1, 0, byteArrayOf(1, 2, 3, 4))

    @Test fun preservesMinimumBodyAndUnsignedFields() {
        val f = frame().copy(opcode = 0xffffffffL, parameter = 0xffffffffL)
        val raw = EpsonFrameCodec.encode(f)
        val result = EpsonFrameCodec.read(ByteArrayInputStream(raw))!!
        assertEquals(20, raw.size)
        assertArrayEquals(raw, EpsonFrameCodec.encode(result))
        assertTrue(result.payload.isEmpty())
    }

    @Test fun fragmentedAndConcatenatedFramesAndCleanEof() {
        val raw = EpsonFrameCodec.encode(frame())
        val input = object : FilterInputStream(ByteArrayInputStream(raw + raw)) {
            override fun read(b: ByteArray, off: Int, len: Int) = super.read(b, off, minOf(7, len))
        }
        repeat(2) { assertArrayEquals(raw, EpsonFrameCodec.encode(EpsonFrameCodec.read(input)!!)) }
        assertNull(EpsonFrameCodec.read(input))
    }

    @Test fun rejectsEveryTruncatedPrefix() {
        val raw = EpsonFrameCodec.encode(frame())
        for (size in 1 until raw.size) {
            try { EpsonFrameCodec.read(ByteArrayInputStream(raw.copyOf(size))); fail("prefix $size") }
            catch (_: EOFException) { }
        }
    }

    @Test fun unsignedOversizeRejectedBeforeReadingBody() {
        val raw = EpsonFrameCodec.encode(frame())
        ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).putInt(12, -1)
        try { EpsonFrameCodec.read(ByteArrayInputStream(raw)); fail("length") }
        catch (_: IllegalArgumentException) { }
    }

    @Test fun extractsKnownPoseAndRetainsUnknownTail() {
        val body = ByteBuffer.allocate(152).order(ByteOrder.LITTLE_ENDIAN)
        listOf(0.0, 415.0, 570.0, 0.0, -90.0, -90.0).forEach { body.putDouble(it) }
        body.put(151, 99)
        val f = frame().copy(opcode = 0x229, declaredLength = 152, wireBody = body.array())
        val result = EpsonFrameCodec.read(ByteArrayInputStream(EpsonFrameCodec.encode(f)))!!
        assertEquals(CartesianPose(0.0, 415.0, 570.0, 0.0, -90.0, -90.0), result.poseOrNull())
        assertArrayEquals(body.array(), result.wireBody)
    }
}
