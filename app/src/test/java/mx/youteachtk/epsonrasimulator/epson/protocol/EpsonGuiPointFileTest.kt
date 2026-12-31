package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory
import mx.youteachtk.epsonrasimulator.runtime.RuntimeCommand
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** RC+ 7 point-editor Save All body, with its machine-specific ENVT header removed. */
class EpsonGuiPointFileTest {
    private fun fixture() = requireNotNull(javaClass.getResourceAsStream("/epson/point-editor-v2.pts"))
        .bufferedReader(Charsets.US_ASCII).use { it.readText().replace("\r\n", "\n") }

    @Test fun editorBodyPreservesMasksAndIgnoresUndefinedFlagBackingValues() {
        val points = EpsonPointTable.parse(fixture().toByteArray())
        assertEquals(setOf(0, 200, 201, 202, 203, 299), points.keys)
        for (index in 200..203) {
            val taught = points.getValue(index)
            assertEquals(262080, taught.undefinedMask)
            assertTrue(taught.coordinatesDefined)
            assertEquals(TaskPointConfiguration(), taught.configuration)
        }
        val edited = points.getValue(299)
        assertEquals("DraftOnly", edited.label)
        assertEquals(88.0, edited.pose.x, 0.0)
        assertEquals(384, edited.undefinedMask)
        assertEquals(TaskPointConfiguration.NATIVE_XY, edited.configuration)
        assertEquals(points, EpsonPointTable.parse(EpsonPointTable.encode(points)))
        assertEquals(points, EpsonPointTable.parse(fixture().replace("=False", "=True").toByteArray()))
    }

    @Test fun editorUploadCommitsAndChangesNextRunWithoutReopeningProgram() {
        val files = EpsonProjectFileStore()
        val owner = Any()
        check(files.acquire(owner))
        check(files.commit(owner, "editor.sprj", "SystemProperties {\nsGUID=\"12345678-1234-1234-1234-123456789abc\"\n}".toByteArray()))
        check(files.commit(owner, "main.prg", "Function main\nOut 9,CX(P299)\nFend".toByteArray()))
        check(files.commit(owner, "robot1.pts", EpsonPointTable.encode(mapOf(299 to EpsonPointData(CartesianPose(77.0, 0.0, 0.0))))))
        files.release(owner)
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonSourceProgramController(runtime, files)
        assertTrue(controller.open())
        val bytes = fixture().toByteArray()
        assertTrue(controller.canCommitPointFile("robot1.pts", bytes))
        val transfer = EpsonFileTransferProtocol(1, files,
            beforePointCommit = controller::canCommitPointFile, pointCommitted = controller::pointFileCommitted)
        try {
            val path = "\\Mounted Volume\\Project\\robot1.pts\u0000".toByteArray()
            val header = ByteArray(300)
            ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).putInt(0, 32).putInt(4, bytes.size)
            path.copyInto(header, 40)
            assertEquals(0x98L, transfer.respond(frame(0x97, 1, path))!!.opcode)
            assertEquals(0x65L, transfer.respond(frame(0x14, bytes = header))!!.opcode)
            assertEquals(0x16L, transfer.respond(frame(0x15, (1L shl 16) + bytes.size, bytes))!!.opcode)
            assertEquals(0x65L, transfer.respond(frame(0x17))!!.opcode)
        } finally {
            transfer.close()
        }
        assertArrayEquals(bytes, files.snapshot().getValue("robot1.pts"))
        assertEquals(88.0, controller.editorPoint(299)!!.pose.x, 0.0)
        assertEquals(TaskPointConfiguration(), controller.editorPoint(200)!!.configuration)
        assertTrue(controller.start(owner, "main"))
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
        assertEquals(88, IoRuntime.outputByte(runtime.state.ioState, 9))
    }

    @Test fun maximumThousandPointEditorFileFitsTheBoundedParser() {
        val body = fixture()
        val header = body.substringBefore("Point1 {").replace("nNumberOfPoints=6", "nNumberOfPoints=1000")
        val firstPoint = body.substringAfter("Point1 {").substringBefore("}")
        val maximum = buildString {
            append(header)
            repeat(1000) { index ->
                append("Point${index + 1} {")
                append(firstPoint.replace("nNumber=0\n", "nNumber=$index\n"))
                append("}\n")
            }
        }
        assertTrue(maximum.lines().size > 25000)
        val points = EpsonPointTable.parse(maximum.toByteArray())
        assertEquals(1000, points.size)
        assertEquals(TaskPointConfiguration.NATIVE_XY, points.getValue(999).configuration)
        assertThrows(IllegalArgumentException::class.java) {
            EpsonPointTable.parse(maximum.replace("nNumberOfPoints=1000", "nNumberOfPoints=1001").toByteArray())
        }
    }

    @Test fun malformedOrUnsupportedEditorFieldsAreRejected() {
        val body = fixture()
        val mutations = listOf(
            "nDisplayMode=4" to "nDisplayMode=-1",
            "nDisplayMode=4" to "nDisplayMode=2147483648",
            "nDisplayMode=4" to "nDisplayMode=4\nnDisplayMode=4",
            "nDisplayMode=4" to "nUnknownDisplay=4",
            "bDisplayR=False" to "bDisplayR=invalid",
            "nNumberOfJoints=6" to "nNumberOfJoints=7",
            "nJ1Flag=0" to "nJ1Flag=1",
            "nJ2Flag=0" to "nJ2Flag=1",
            "rJ1Angle=0" to "rJ1Angle=1",
            "rJ4Angle=0" to "rJ4Angle=NaN",
            "bSimVisible=False" to "bSimVisible=invalid",
            "bSimVisible=False" to "bUnknown=False",
            "nHand=1" to "nHand=3",
            "nJ6Flag=0" to "nJ6Flag=128",
            "nJ4Flag=0" to "nJ4Flag=0\nnJ4Flag=0",
            "nHand=1\n" to "",
            "rR=0" to "rR=1"
        )
        for ((from, to) in mutations) {
            assertThrows("Accepted $to", IllegalArgumentException::class.java) {
                EpsonPointTable.parse(body.replace(from, to).toByteArray())
            }
        }
    }

    @Test fun invalidEditorFileIsRejectedByCommitValidator() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonSourceProgramController(runtime, EpsonProjectFileStore())
        assertFalse(controller.canCommitPointFile("robot1.pts", fixture().replace("nJ1Flag=0", "nJ1Flag=1").toByteArray()))
    }

    private fun frame(opcode: Long, parameter: Long = 0, bytes: ByteArray = byteArrayOf()) =
        EpsonFrame(1, 0, opcode, parameter, bytes.size, bytes.copyOf(maxOf(4, bytes.size)))
}
