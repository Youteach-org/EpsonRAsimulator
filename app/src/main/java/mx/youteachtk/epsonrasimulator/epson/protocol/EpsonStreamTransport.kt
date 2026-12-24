package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

/** One exclusive, ordered byte stream; protocol and runtime are transport independent. */
interface EpsonStreamListener : Closeable {
    val transport: String
    val port: Int
    val isClosed: Boolean
    fun accept(): EpsonStreamPeer
}

interface EpsonStreamPeer : Closeable {
    val description: String
    val input: InputStream
    val output: OutputStream
    val isClosed: Boolean
    fun setReadTimeout(millis: Int)
}

internal class EpsonLoopbackListener(requestedPort: Int) : EpsonStreamListener {
    private val socket = ServerSocket().apply {
        require(requestedPort in 0..65535)
        try { bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), requestedPort), 1) }
        catch (error: Exception) { close(); throw error }
    }
    override val transport = "USB"
    override val isClosed get() = socket.isClosed
    override val port get() = socket.localPort
    override fun accept(): EpsonStreamPeer = TcpPeer(socket.accept())
    override fun close() = socket.close()

    private class TcpPeer(private val socket: Socket) : EpsonStreamPeer {
        override val description get() = socket.remoteSocketAddress.toString()
        override val input get() = socket.getInputStream()
        override val output get() = socket.getOutputStream()
        override val isClosed get() = socket.isClosed
        override fun setReadTimeout(millis: Int) { socket.soTimeout = millis; socket.tcpNoDelay = true }
        override fun close() = socket.close()
    }
}
