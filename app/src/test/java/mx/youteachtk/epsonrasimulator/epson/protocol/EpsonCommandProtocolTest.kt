package mx.youteachtk.epsonrasimulator.epson.protocol

import org.junit.Assert.*
import org.junit.Test

class EpsonCommandProtocolTest {
    @Test fun guiPrintUsesItsOwnAcknowledgementAndObservedCompletionRecord() {
        val protocol=EpsonCommandProtocol(EpsonSimulationProtocol(123)) { "123" }
        val frames=protocol.exchange(command("Print 123",1).copy(opcode=0x2bc))
        assertEquals(listOf(0x2dbL,0x2c0L,0x2f3L,0x2f1L,0x2dcL),frames.map { it.opcode })
        assertArrayEquals(byteArrayOf(0xbc.toByte(),2,0,0),frames[1].wireBody)
        assertEquals(" 123\r\n\u0000",frames[2].payload.toString(Charsets.US_ASCII))
        assertArrayEquals(ByteArray(94),frames[3].wireBody)
        assertEquals(0x66L,protocol.exchange(command("Print 123").copy(opcode=0x2bc)).single().opcode)
    }
    private fun command(text: String, parameter: Long = 0x01000001): EpsonFrame {
        val body = (text + '\u0000').toByteArray(Charsets.US_ASCII)
        return EpsonFrame(7, 111, 0x2c8, parameter, body.size, body.copyOf(maxOf(4, body.size)))
    }

    @Test fun successfulPrintProducesObservedAcceptanceOutputAndCompletionSequence() {
        val executed = mutableListOf<String>()
        val protocol = EpsonCommandProtocol(EpsonSimulationProtocol(4321)) { text ->
            executed += text
            text.substringAfter(' ')
        }
        val frames = protocol.exchange(command("Print 123"))
        assertEquals(listOf("Print 123"), executed)
        assertEquals(listOf(0x2dbL, 0x2c0L, 0x2f3L, 0x2f1L, 0x2dcL), frames.map { it.opcode })
        assertEquals(listOf(0, 7, 7, 7, 0), frames.map { it.fieldA })
        assertTrue(frames.all { it.fieldB == 4321 })
        assertArrayEquals(byteArrayOf(0xc8.toByte(), 2, 0, 0), frames[1].wireBody)
        assertEquals(" 123\r\n\u0000", frames[2].payload.toString(Charsets.US_ASCII))
        assertEquals(65665L, frames[2].parameter)
        assertEquals(94, frames[3].declaredLength)
        assertArrayEquals(ByteArray(94), frames[3].wireBody)
        assertEquals(" 456\r\n\u0000", protocol.exchange(command("Print 456"))[2].payload.toString(Charsets.US_ASCII))
    }

    @Test fun rejectedOrUnavailableExecutionNeverAcknowledgesSuccess() {
        val protocol = EpsonCommandProtocol(EpsonSimulationProtocol(1)) { null }
        assertEquals(0x66L, protocol.exchange(command("Print Tool")).single().opcode)
        val base = EpsonCommandProtocol(EpsonSimulationProtocol(1))
        assertEquals(0x66L, base.exchange(command("Print 123")).single().opcode)
    }

    @Test fun motionUnknownRobotFlagsAndMalformedStringsNeverReachExecutor() {
        var calls = 0
        val protocol = EpsonCommandProtocol(EpsonSimulationProtocol(1)) { calls++; "unexpected" }
        val cases = listOf(command("Motor On"), command("Go P0"), command("Printer 1"),
            command("Print 1", 2), command("Print 1", 0x02000001),
            command("Print 1\u0000Motor On"), command("Print 1").copy(declaredLength = 7),
            command("Print " + "1".repeat(1100)))
        for (request in cases) assertEquals(0x66L, protocol.exchange(request).single().opcode)
        assertEquals(0, calls)
    }

    @Test fun versionAndKeepaliveStillUseBaseProtocolAndOutputIsBounded() {
        val protocol = EpsonCommandProtocol(EpsonSimulationProtocol(1)) { "x".repeat(4097) }
        assertEquals(0x66L, protocol.exchange(command("Print 1")).single().opcode)
        assertEquals(0x71L, protocol.exchange(EpsonFrame(1, 0, 0x70, 1, 0, ByteArray(4))).single().opcode)
        assertTrue(protocol.exchange(EpsonFrame(0, 0, 0x10, 4, 0, ByteArray(4))).isEmpty())
    }

    @Test fun emptyPrintKeepsMinimumWireBodyAndQuotedTextHasNoNumericPadding() {
        val blank = EpsonCommandProtocol(EpsonSimulationProtocol(1)) { "" }.exchange(command("Print"))
        blank.forEach { EpsonFrameCodec.encode(it) }
        assertEquals("\r\n\u0000", blank[2].payload.toString(Charsets.US_ASCII))
        val quoted = EpsonCommandProtocol(EpsonSimulationProtocol(1)) { "RA" }.exchange(command("Print \"RA\""))
        assertEquals("RA\r\n\u0000", quoted[2].payload.toString(Charsets.US_ASCII))
    }
}
