package mx.youteachtk.epsonrasimulator.epson.protocol

import org.junit.Assert.*
import org.junit.Test

class EpsonPointFileEnvelopeTest {
    @Test fun writesIndependentlyAcceptedPlainHeaderWithAccurateLengthAndSimulatorIdentity() {
        val body="sVersion=\"2.0.0\"\r\nnNumberOfPoints=0\r\n".toByteArray(Charsets.US_ASCII)
        val result=EpsonPointFileEnvelope.wrap(body,0)
        val expected="ENVT0100,LM:1970/01/01 00:00:00:000,DS:${(96+body.size).toString().padStart(10,'0')},CS:00000,MA:02-00-00-00-00-01,EI:           \r\n"
        assertEquals(96,expected.length)
        assertEquals(expected,result.copyOfRange(0,96).toString(Charsets.US_ASCII))
        assertArrayEquals(body,result.copyOfRange(96,result.size))
        assertTrue(EpsonPointTable.parse(result).isEmpty())
        body[0]=0;assertEquals('s'.code,result[96].toInt())
    }
    @Test fun invalidTextDatesAndTotalFileOverflowCannotBePublishedAsNativePointFiles() {
        for(body in listOf(byteArrayOf(),byteArrayOf(0),byteArrayOf(0x80.toByte()),ByteArray(EpsonProjectFileStore.MAX_FILE_BYTES-95){32})) {
            try {EpsonPointFileEnvelope.wrap(body,0);fail("Expected bounded ASCII point body rejection")}
            catch(_:IllegalArgumentException) {}
        }
        try {EpsonPointFileEnvelope.wrap(byteArrayOf(65),Long.MAX_VALUE);fail("Expected four-digit year rejection")}
        catch(_:IllegalArgumentException) {}
    }
}
