package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory
import mx.youteachtk.epsonrasimulator.runtime.RuntimeCommand
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import org.junit.Assert.*
import org.junit.Test

/** Wire requests captured from installed SpelGetIoINW / SpelGetIoOUTW. */
class EpsonNativeWordIoProtocolTest {
    private fun request(word: Int, count: Int, input: Boolean) = EpsonFrame(
        1, 0, 0x214, ((word * 2L) shl 16) or
            (if (input) 0x200L else 0x500L) or (count * 2L), 0, ByteArray(4))

    @Test fun nativeWordRequestsPreserveCanonicalLittleEndianBytes() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val protocol = runtimeIoProtocol(12, runtime)
        for (bit in listOf(16, 23, 24, 31, 4095)) {
            runtime.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(bit), true))
            runtime.dispatch(RuntimeCommand.SetDigitalOutput(DigitalIoAddress(bit), true))
        }
        val before = runtime.state
        for (input in listOf(true, false)) {
            // Preserve input byte 3 too: a native client's masking must not mutate canonical I/O.
            val first = protocol.respond(request(1, 2, input))!!
            assertEquals(0x215L, first.opcode)
            assertEquals(4L, first.parameter)
            assertEquals(4, first.declaredLength)
            assertArrayEquals(byteArrayOf(0x81.toByte(), 0x81.toByte(), 0, 0), first.wireBody)
            val last = protocol.respond(request(255, 1, input))!!
            assertEquals(2L, last.parameter)
            assertEquals(2, last.declaredLength)
            assertArrayEquals(byteArrayOf(0, 0x80.toByte(), 0, 0), last.wireBody)
            val maximum = protocol.respond(request(129, 127, input))!!
            assertEquals(254L, maximum.parameter)
            assertEquals(254, maximum.declaredLength)
            assertEquals(254, maximum.wireBody.size)
            assertEquals(0x80.toByte(), maximum.wireBody.last())
        }
        assertEquals(before, runtime.state)
    }

    @Test fun nativeWordRangesAndMalformedFramesRejectWithoutEffects() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val protocol = runtimeIoProtocol(12, runtime)
        val before = runtime.state
        for (input in listOf(true, false)) {
            val valid = request(1, 1, input)
            for (frame in listOf(request(255, 2, input), request(256, 1, input),
                request(130, 127, input), valid.copy(declaredLength = 2),
                valid.copy(wireBody = byteArrayOf(1, 0, 0, 0)))) {
                val rejected = protocol.respond(frame)!!
                assertEquals(0x66L, rejected.opcode)
                assertEquals(4660L, rejected.parameter)
            }
        }
        assertEquals(before, runtime.state)
    }
}
