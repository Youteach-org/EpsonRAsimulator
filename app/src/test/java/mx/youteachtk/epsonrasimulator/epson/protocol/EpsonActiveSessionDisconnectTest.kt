package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory
import mx.youteachtk.epsonrasimulator.runtime.RuntimeCommand
import mx.youteachtk.epsonrasimulator.runtime.SharedRuntime
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import org.junit.Assert.*
import org.junit.Test
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class EpsonActiveSessionDisconnectTest {
    // Catches a disconnect accepted as a no-op, incomplete owner cleanup, stale
    // callbacks closing the replacement, and inability to restart an aborted task.
    @Test fun globalDisconnectDuringMotionRetainsStateAndRequiresExplicitRestartOnSameSocket() {
        val owner = Executors.newSingleThreadExecutor()
        val runtime = owner.submit<SharedRuntime> { AppRuntimeFactory.createDefault().runtime }.get()
        val files = EpsonProjectFileStore()
        val upload = Any()
        check(files.acquire(upload))
        check(files.commit(upload, "lab.sprj",
            "SystemProperties {\nsGUID=\"12345678-1234-1234-1234-123456789abc\"\n}".toByteArray()))
        check(files.commit(upload, "main.prg",
            "Function main\nOn 73\nSpeed 25\nGo JA(10,0,0,0,0,0)\nOn 74\nFend".toByteArray()))
        check(files.commit(upload, "robot1.pts",
            EpsonPointTable.encode(mapOf(299 to EpsonPointData(CartesianPose(91.0, 0.0, 0.0))))))
        files.release(upload)
        val originalFiles = files.snapshot()
        val programs = EpsonSourceProgramController(runtime, files)
        val motion = owner.submit<EpsonJointMotionController> { EpsonJointMotionController(runtime) }.get()
        val base = EpsonSimulationProtocol(123)
        val commands = EpsonCommandProtocol(base)
        val callbacks = LinkedBlockingQueue<Callbacks>()
        val server = EpsonTcpServer(base::greeting, commands::exchange)
        server.setSessionFactory { emit, abort ->
            EpsonRemoteMotionSession(base, commands, motion, { owner.execute(it) }, emit, abort,
                programs = EpsonProgramProtocol(123, programs, emit = emit),
                io = runtimeIoProtocol(123, runtime)).also { callbacks.add(Callbacks(emit, abort)) }
        }
        try {
            Socket("127.0.0.1", server.start(0)).use { socket ->
                socket.soTimeout = 3000
                assertEquals(0x0fL, read(socket).opcode)
                val retired = next(callbacks)
                send(socket, request(0x15e))
                assertEquals(0x65L, read(socket).opcode)
                send(socket, request(0x193))
                val firstStart = readThrough(socket, 0x65)
                assertEquals(1, firstStart.count { it.opcode == 0x2efL && it.parameter == 0x10001L })
                val stoppedPose = owner.submit<List<Double>> {
                    runtime.dispatch(RuntimeCommand.AdvanceSimulation(1000))
                    assertEquals(TaskStatus.WAITING, runtime.state.taskState.tasks.values.single().status)
                    assertTrue(runtime.state.jointState.values[0] > 0.0)
                    assertTrue(runtime.state.jointState.values[0] < 10.0)
                    assertNotNull(runtime.state.motionOwner)
                    runtime.state.jointState.values.toList()
                }.get()

                send(socket, EpsonFrame(0, 301, 0x0f, 4, 0, byteArrayOf(1, 0, 0, 0)))
                next(callbacks)
                // Retired asynchronous work must neither leak a reply nor abort
                // the transport used by the new real handler.
                retired.emit(listOf(request(0xdead)))
                retired.abort()
                send(socket, EpsonFrame(0, 301, 0x0f, 1, 0, ByteArray(4)))
                val greeting = read(socket)
                assertEquals(0x0fL, greeting.opcode)
                assertEquals(2L, greeting.parameter)
                send(socket, request(0x16b))
                val opened = read(socket) // Owner-thread barrier after cleanup.
                assertEquals(0x16cL, opened.opcode)
                assertEquals(1L, opened.parameter)
                owner.submit {
                    assertEquals(TaskStatus.ABORTED, runtime.state.taskState.tasks.values.single().status)
                    assertNull(runtime.state.motionOwner)
                    runtime.dispatch(RuntimeCommand.AdvanceSimulation(20000))
                    assertEquals(stoppedPose, runtime.state.jointState.values)
                    assertEquals(true, runtime.state.ioState.outputs[DigitalIoAddress(73)])
                    assertNotEquals(true, runtime.state.ioState.outputs[DigitalIoAddress(74)])
                }.get()
                assertEquals(originalFiles.keys, files.snapshot().keys)
                originalFiles.forEach { (name, bytes) -> assertArrayEquals(bytes, files.snapshot()[name]) }
                send(socket, request(0x16b))
                assertEquals(0x16cL, read(socket).opcode) // No replay/terminal event ahead of query.

                send(socket, request(0x193))
                val secondStart = readThrough(socket, 0x65)
                assertEquals(1, secondStart.count { it.opcode == 0x2efL && it.parameter == 0x10001L })
                owner.submit {
                    runtime.dispatch(RuntimeCommand.AdvanceSimulation(20000))
                    assertEquals(TaskStatus.FINISHED, runtime.state.taskState.tasks.values.single().status)
                    assertEquals(listOf(10.0, 0.0, 0.0, 0.0, 0.0, 0.0), runtime.state.jointState.values)
                    assertEquals(true, runtime.state.ioState.outputs[DigitalIoAddress(74)])
                }.get()
                send(socket, request(0x16b))
                val finished = readThrough(socket, 0x16c)
                assertEquals(1, finished.count { it.opcode == 0x2efL && it.parameter == 0x10003L })
                assertFalse(finished.any { it.opcode == 0x2efL && it.parameter == 0x10002L })
                assertEquals(1L, server.status().connections)
                assertNotNull(server.status().peer)
                assertNull(server.status().lastError)
            }
        } finally {
            server.close()
            owner.submit { motion.close() }.get()
            owner.shutdownNow()
            owner.awaitTermination(2, TimeUnit.SECONDS)
        }
    }

    private data class Callbacks(val emit: (List<EpsonFrame>) -> Unit, val abort: () -> Unit)
    private fun request(op: Long) = EpsonFrame(1, 301, op, 0, 0, ByteArray(4))
    private fun send(socket: Socket, frame: EpsonFrame) = socket.getOutputStream().write(EpsonFrameCodec.encode(frame))
    private fun read(socket: Socket) = requireNotNull(EpsonFrameCodec.read(socket.getInputStream()))
    private fun <T> next(queue: LinkedBlockingQueue<T>): T =
        requireNotNull(queue.poll(3, TimeUnit.SECONDS)) { "Expected the next real logical session" }
    private fun readThrough(socket: Socket, opcode: Long): List<EpsonFrame> {
        val frames = mutableListOf<EpsonFrame>()
        repeat(16) {
            val frame = read(socket)
            frames.add(frame)
            if (frame.opcode == opcode) return frames
            assertTrue("Unexpected reply before opcode $opcode: ${frame.opcode}",
                frame.opcode in setOf(0x2efL, 0x2eeL))
        }
        error("Reply opcode $opcode was not received")
    }
}
