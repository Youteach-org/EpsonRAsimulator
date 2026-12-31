package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory
import mx.youteachtk.epsonrasimulator.runtime.RuntimeCommand
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.ByteBuffer
import java.nio.ByteOrder

class EpsonGuiPointPersistenceTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun nativeEditorEnvelopePersistsAfterRuntimeSaveAndFinishedTask() {
        val directory = temporary.newFolder()
        val repository = EpsonSavedPointRepository(directory)
        val files = EpsonProjectFileStore(repository)
        val owner = Any()
        val project = "SystemProperties {\nsGUID=\"12345678-1234-1234-1234-123456789abc\"\n}".toByteArray()
        val source = "Function main\nCX(P299)=77\nSavePoints \"robot1.pts\"\nOut 9,CX(P299)\nFend\n" +
            "Function runedit\nLoadPoints \"robot1.pts\"\nOut 9,CX(P299)\nFend"
        val initialBody = requireNotNull(javaClass.getResourceAsStream("/epson/point-editor-v2.pts")).readBytes()
        check(files.acquire(owner))
        check(files.commit(owner, "editor.sprj", project))
        check(files.commit(owner, "main.prg", source.toByteArray()))
        check(files.commit(owner, "robot1.pts", EpsonPointFileEnvelope.wrap(initialBody), persistPoints = false))
        files.release(owner)
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonSourceProgramController(runtime, files)
        assertTrue(controller.open())
        assertTrue(controller.start(owner, "main"))
        repeat(10) { runtime.dispatch(RuntimeCommand.AdvanceSimulation(100)) }
        val task = runtime.state.taskState.tasks.values.single()
        assertEquals(task.failureMessage, TaskStatus.FINISHED, task.status)
        assertEquals(77, IoRuntime.outputByte(runtime.state.ioState, 9))
        val identity = requireNotNull(files.activeProjectIdentity())
        assertEquals(77.0, EpsonPointTable.parse(repository.load(identity).getValue("robot1.pts")).getValue(299).pose.x, 0.0)

        val editedBody = initialBody.toString(Charsets.US_ASCII).replace("rX=88", "rX=90").toByteArray()
        val edited = EpsonPointFileEnvelope.wrap(editedBody)
        assertTrue(controller.canCommitPointFile("robot1.pts", edited))
        val transfer = EpsonFileTransferProtocol(1, files,
            beforePointCommit = controller::canCommitPointFile,
            pointCommitted = controller::pointFileCommitted,
            persistPointCommit = { controller.editorProjectIdentity() != null })
        try {
            val path = "\\Mounted Volume\\Project\\robot1.pts\u0000".toByteArray()
            val metadata = ByteArray(300)
            ByteBuffer.wrap(metadata).order(ByteOrder.LITTLE_ENDIAN).putInt(0, 32).putInt(4, edited.size)
            path.copyInto(metadata, 40)
            // Actual RC+ Save All uses 0x10001; ordinary project imports use 1.
            assertEquals(35, path.size)
            assertEquals(0x98L, transfer.respond(frame(0x97, 0x10001, path))!!.opcode)
            assertEquals(0x65L, transfer.respond(frame(0x14, bytes = metadata))!!.opcode)
            assertEquals(0x16L, transfer.respond(frame(0x15, (1L shl 16) + edited.size, edited))!!.opcode)
            assertEquals(0x65L, transfer.respond(frame(0x17))!!.opcode)
            assertEquals(0x98L, transfer.respond(frame(0x97, 5))!!.opcode)
        } finally {
            transfer.close()
        }
        assertArrayEquals(edited, files.snapshot().getValue("robot1.pts"))
        assertArrayEquals(edited, EpsonSavedPointRepository(directory).load(identity).getValue("robot1.pts"))
        assertEquals(90.0, controller.editorPoint(299)!!.pose.x, 0.0)
        assertTrue(controller.start(owner, "runedit"))
        repeat(10) { runtime.dispatch(RuntimeCommand.AdvanceSimulation(100)) }
        assertEquals(TaskStatus.FINISHED, runtime.state.taskState.tasks.values.single().status)
        assertEquals(90, IoRuntime.outputByte(runtime.state.ioState, 9))

        val restored = EpsonProjectFileStore(EpsonSavedPointRepository(directory))
        check(restored.acquire(owner))
        check(restored.commit(owner, "editor.sprj", project))
        check(restored.commit(owner, "main.prg", source.toByteArray()))
        restored.release(owner)
        val nextRuntime = AppRuntimeFactory.createDefault().runtime
        val next = EpsonSourceProgramController(nextRuntime, restored)
        assertTrue(next.open())
        assertTrue(next.start(owner, "runedit"))
        repeat(10) { nextRuntime.dispatch(RuntimeCommand.AdvanceSimulation(100)) }
        assertEquals(TaskStatus.FINISHED, nextRuntime.state.taskState.tasks.values.single().status)
        assertEquals(90, IoRuntime.outputByte(nextRuntime.state.ioState, 9))
    }

    private fun frame(opcode: Long, parameter: Long = 0, bytes: ByteArray = byteArrayOf()) =
        EpsonFrame(1, 0, opcode, parameter, bytes.size, bytes.copyOf(maxOf(4, bytes.size)))
}
