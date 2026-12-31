package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration
import org.junit.Assert.*
import org.junit.Test

class EpsonPartialPointTableTest {
    private fun nativePoint(mask: Int, flags: String = "") = """
        sVersion="2.0.0"
        nNumberOfPoints=1
        Point1 {
        nNumber=7
        sLabel="Inspect"
        sDescription=""
        nUndefined=$mask
        rX=11
        rY=0
        rZ=0
        rU=0
        rV=0
        rW=0
        rR=0
        rS=0
        rT=0
        nLocal=0
        $flags
        }
    """.trimIndent().toByteArray()

    @Test fun nativePartialMasksAndOnlyDefinedFlagFieldsRoundTrip() {
        val cases = listOf(262142 to "", 261630 to "nHand=2", 261118 to "nElbow=2",
            260094 to "nWrist=2", 253950 to "nJ4Flag=1", 258046 to "nJ6Flag=2",
            246270 to "nHand=1\nnElbow=1\nnWrist=1\nnJ6Flag=0\nnJ4Flag=0")
        for ((mask, flags) in cases) {
            val points = EpsonPointTable.parse(nativePoint(mask, flags))
            val point = points.getValue(7)
            assertEquals(mask, point.undefinedMask)
            assertFalse(point.coordinatesDefined)
            assertEquals(11.0, point.pose.x, 0.0)
            assertEquals(points, EpsonPointTable.parse(EpsonPointTable.encode(points)))
        }
    }

    @Test fun encodingPreservesCoordinateMaskAndDoesNotInventMissingFlags() {
        val point = EpsonPointData(CartesianPose(11.0, 0.0, 0.0), label = "Inspect",
            configuration = TaskPointConfiguration(j4 = 1), undefinedMask = 253950)
        val body = EpsonPointTable.encode(mapOf(7 to point)).toString(Charsets.US_ASCII)
        assertTrue(body.contains("nUndefined=253950"))
        assertTrue(body.contains("nJ4Flag=1"))
        for (field in listOf("nHand=", "nElbow=", "nWrist=", "nJ6Flag=")) assertFalse(body.contains(field))
        assertEquals(point, EpsonPointTable.parse(body.toByteArray()).getValue(7))
    }

    @Test fun malformedMaskFlagCombinationsAndUnsupportedAdditionalAxesAreRejected() {
        for (body in listOf(nativePoint(-1), nativePoint(262144), nativePoint(262142, "nHand=3"),
            nativePoint(261630), nativePoint(253950, "nJ4Flag=128"),
            nativePoint(262142).toString(Charsets.US_ASCII).replace("rR=0", "rR=1").toByteArray())) {
            assertThrows(IllegalArgumentException::class.java) { EpsonPointTable.parse(body) }
        }
    }
}
