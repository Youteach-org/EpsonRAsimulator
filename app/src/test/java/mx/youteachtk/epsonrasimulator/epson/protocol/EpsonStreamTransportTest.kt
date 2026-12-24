package mx.youteachtk.epsonrasimulator.epson.protocol

import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test

/** Exercises the Bluetooth byte-stream seam without claiming a physical radio test. */
class EpsonStreamTransportTest {
    private fun query() = EpsonFrame(1, 123, 0x70, 1, 0, ByteArray(4))
    private fun bluetoothStream(): EpsonStreamListener {
        val loopback = EpsonLoopbackListener(0)
        return object : EpsonStreamListener by loopback { override val transport = "Bluetooth" }
    }

    @Test fun usbDefaultAndTransportSwitchRequiresExplicitStop() {
        val server = EpsonTcpServer { listOf(it) }
        try {
            assertEquals("USB", server.status().transport)
            server.start(0)
            var created = false
            try {
                server.startTransport { created = true; bluetoothStream() }
                fail("Must stop USB first")
            } catch (_: IllegalStateException) { }
            assertFalse(created)
            assertEquals("USB", server.status().transport)
            server.close()
            server.startTransport(::bluetoothStream)
            assertEquals("Bluetooth", server.status().transport)
            server.close()
            server.start(0)
            assertEquals("USB", server.status().transport)
        } finally { server.close() }
    }

    @Test fun alternateStreamUsesSameFramingClosesSessionsAndReconnectsWithoutReplay() {
        val closed = CountDownLatch(2)
        val server = EpsonTcpServer { error("Session must handle frames") }
        server.setSessionFactory { emit, _ ->
            object : EpsonPeerSession {
                override fun receive(frame: EpsonFrame) { emit(listOf(frame.copy(opcode = 0x71))) }
                override fun close() { closed.countDown() }
            }
        }
        try {
            val port = server.startTransport(::bluetoothStream)
            repeat(2) {
                Socket("127.0.0.1", port).use { peer ->
                    peer.soTimeout = 2000
                    EpsonFrameCodec.encode(query()).forEach { peer.getOutputStream().write(it.toInt()) }
                    assertEquals(0x71L, EpsonFrameCodec.read(peer.getInputStream())!!.opcode)
                }
            }
            assertTrue(closed.await(2, TimeUnit.SECONDS))
            val status = server.status()
            assertEquals(2L, status.received)
            assertEquals(2L, status.sent)
            assertEquals(2L * EpsonFrameCodec.encode(query()).size, status.receivedBytes)
            assertEquals(status.receivedBytes, status.sentBytes)
            assertEquals(2L, status.connections)
            assertTrue(status.running)
            assertEquals("Bluetooth", status.transport)
        } finally { server.close() }
    }

    @Test fun failedBluetoothStartNeverFallsBackAndCanRetryUsb() {
        val server = EpsonTcpServer { listOf(it) }
        try {
            try { server.startTransport { throw java.io.IOException("Radio unavailable") }; fail() }
            catch (_: java.io.IOException) { }
            assertFalse(server.status().running)
            assertEquals(0L, server.status().connections)
            assertTrue(server.start(0) > 0)
        } finally { server.close() }
    }

    @Test fun backgroundGateRejectsBluetoothBeforeOpeningRadio() {
        val server = EpsonTcpServer { listOf(it) }
        server.setStartAllowed(false)
        var created = false
        try { server.startTransport { created = true; bluetoothStream() }; fail() }
        catch (_: IllegalStateException) { }
        assertFalse(created)
    }
}
