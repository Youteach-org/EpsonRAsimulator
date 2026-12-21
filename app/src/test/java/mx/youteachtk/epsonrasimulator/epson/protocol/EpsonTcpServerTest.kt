package mx.youteachtk.epsonrasimulator.epson.protocol

import java.net.Socket
import java.io.ByteArrayInputStream
import org.junit.Assert.*
import org.junit.Test

class EpsonTcpServerTest {
    @Test fun usbLabIdleTimeoutIsBoundedAndConfiguredBeforeStart() {
        val server = EpsonTcpServer { listOf(it) }
        try {
            try { server.setIdleTimeoutMillis(0); fail("unbounded idle") } catch (_: IllegalArgumentException) { }
            try { server.setIdleTimeoutMillis(300001); fail("excessive idle") } catch (_: IllegalArgumentException) { }
            server.setIdleTimeoutMillis(100)
            val port=server.start(0)
            try { server.setIdleTimeoutMillis(1000); fail("live change") } catch (_: IllegalStateException) { }
            Socket("127.0.0.1",port).use { socket ->
                socket.soTimeout=2000
                assertEquals(-1,socket.getInputStream().read())
            }
        } finally { server.close() }
    }
    @Test fun asynchronousSessionCanReplyAndIsClosedOnDisconnect() {
        val received = java.util.concurrent.CountDownLatch(1)
        val closed = java.util.concurrent.CountDownLatch(1)
        var emit: ((List<EpsonFrame>) -> Unit)? = null
        val server = EpsonTcpServer { emptyList() }
        server.setSessionFactory { send, _ ->
            emit = send
            object : EpsonPeerSession {
                override fun receive(frame: EpsonFrame) { received.countDown() }
                override fun close() { closed.countDown() }
            }
        }
        try {
            val port = server.start(0)
            Socket("127.0.0.1", port).use { socket ->
                socket.soTimeout = 2000
                socket.getOutputStream().write(EpsonFrameCodec.encode(query()))
                assertTrue(received.await(2, java.util.concurrent.TimeUnit.SECONDS))
                emit!!(listOf(query().copy(opcode = 0x71)))
                assertEquals(0x71L, EpsonFrameCodec.read(socket.getInputStream())!!.opcode)
            }
            assertTrue(closed.await(2, java.util.concurrent.TimeUnit.SECONDS))
        } finally { server.close() }
    }
    private fun query(op: Long = 0x70) = EpsonFrame(1, 123, op, 1, 0, ByteArray(4))

    @Test fun realSocketFragmentedRequestsReconnectAndStop() {
        val server = EpsonTcpServer { request -> listOf(request.copy(opcode = request.opcode + 1)) }
        val port = server.start(0)
        repeat(2) {
            Socket("127.0.0.1", port).use { socket ->
                socket.soTimeout = 2000
                val raw = EpsonFrameCodec.encode(query())
                raw.forEach { socket.getOutputStream().write(it.toInt()) }
                assertEquals(0x71L, EpsonFrameCodec.read(socket.getInputStream())!!.opcode)
            }
        }
        server.close()
        assertFalse(server.status().running)
        assertEquals(2L, server.status().received)
        assertEquals(2L, server.status().sent)
    }

    @Test fun unsupportedRequestClosesWithoutSuccessAndCanReconnect() {
        val server = EpsonTcpServer { throw UnsupportedOperationException("Unmapped operation") }
        val port = server.start(0)
        Socket("127.0.0.1", port).use { socket ->
            socket.soTimeout = 2000
            socket.getOutputStream().write(EpsonFrameCodec.encode(query(0xdead)))
            assertEquals(-1, socket.getInputStream().read())
        }
        assertEquals(0L, server.status().sent)
        assertTrue(server.status().lastError.orEmpty().contains("Unmapped"))
        server.close()
    }

    @Test fun closeInterruptsIdleClientAndAllowsRestart() {
        val server = EpsonTcpServer { listOf(it) }
        val port = server.start(0)
        Socket("127.0.0.1", port).use {
            server.close()
            assertFalse(server.status().running)
        }
        assertTrue(server.start(0) > 0)
        server.close()
    }

    @Test fun listenerUsesSmallerPayloadLimitThanOfflineCodec() {
        val bytes = EpsonFrameCodec.encode(query().copy(declaredLength = 1024, wireBody = ByteArray(1024)))
        try { EpsonFrameCodec.read(ByteArrayInputStream(bytes), maxPayload = 128); fail("bound") }
        catch (_: IllegalArgumentException) { }
    }

    @Test fun backgroundGateStopsListenerAndRejectsDelayedStart() {
        val server = EpsonTcpServer { listOf(it) }
        server.start(0)
        server.setStartAllowed(false)
        assertFalse(server.status().running)
        try { server.start(0); fail("background start") }
        catch (_: IllegalStateException) { }
        server.setStartAllowed(true)
        assertTrue(server.start(0) > 0)
        server.close()
    }
}
