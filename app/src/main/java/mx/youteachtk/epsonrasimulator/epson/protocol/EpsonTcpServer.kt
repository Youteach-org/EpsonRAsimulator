package mx.youteachtk.epsonrasimulator.epson.protocol

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

data class EpsonServerStatus(
    val running: Boolean = false,
    val port: Int = 0,
    val peer: String? = null,
    val received: Long = 0,
    val sent: Long = 0,
    val lastOpcode: Long? = null,
    val lastError: String? = null,
    val log: List<String> = emptyList()
)

/** Simulation-only loopback listener. No outbound connection or physical controller access.
 * One peer at a time; bounded frames, idle timeout, bounded diagnostics, explicit stop.
 * The injected handler owns protocol policy. Unsupported requests close without fake success.
 */
class EpsonTcpServer(
    private val greeting: (() -> EpsonFrame)? = null,
    private val handler: (EpsonFrame) -> List<EpsonFrame>
) : AutoCloseable {
    private val lock = Any()
    private var listener: ServerSocket? = null
    private var client: Socket? = null
    private var worker: Thread? = null
    private var current = EpsonServerStatus()
    private var startAllowed = true
    private var idleTimeoutMillis = 3000
    private var sessionFactory: (((List<EpsonFrame>) -> Unit, () -> Unit) -> EpsonPeerSession)? = null

    fun setSessionFactory(factory: ((List<EpsonFrame>) -> Unit, () -> Unit) -> EpsonPeerSession) = synchronized(lock) {
        check(listener == null) { "Configure sessions before starting the server" }
        sessionFactory = factory
    }

    fun status(): EpsonServerStatus = synchronized(lock) { current.copy(log = current.log.toList()) }

    /** USB enumeration can precede opening RC+ by minutes. Keep the wait bounded
     * and explicit; ordinary callers retain the short timeout. */
    fun setIdleTimeoutMillis(timeout: Int) = synchronized(lock) {
        check(listener == null) { "Configure idle timeout before starting the server" }
        require(timeout in 100..300000) { "Idle timeout must be 100..300000 ms" }
        idleTimeoutMillis = timeout
    }

    fun start(port: Int = 10001): Int = synchronized(lock) {
        check(startAllowed) { "Connection is available only while the app is visible" }
        require(port in 0..65535)
        check(listener == null) { "Server already running" }
        val socket = ServerSocket()
        try {
            socket.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 1)
        } catch (error: Exception) { socket.close(); throw error }
        listener = socket
        current = EpsonServerStatus(running = true, port = socket.localPort,
            log = listOf("SIMULATION • loopback listener started; RC+ compatibility unverified"))
        worker = Thread({ serve(socket) }, "Epson-simulation-TCP").apply { isDaemon = true; start() }
        socket.localPort
    }

    fun setStartAllowed(allowed: Boolean) {
        synchronized(lock) { startAllowed = allowed }
        if (!allowed) close()
    }

    private fun record(message: String) {
        current = current.copy(log = (current.log + message.take(300)).takeLast(200))
    }

    private fun serve(server: ServerSocket) {
        while (!server.isClosed) {
            val peer = try { server.accept() } catch (_: Exception) { break }
            val active = synchronized(lock) {
                if (listener !== server) false else {
                    client = peer
                    current = current.copy(peer = peer.remoteSocketAddress.toString())
                    record("TCP peer accepted (not proof of RC+ negotiation)")
                    true
                }
            }
            if (!active) { peer.close(); break }
            peer.use {
                var session: EpsonPeerSession? = null
                var writer: Thread? = null
                try {
                    peer.soTimeout = synchronized(lock) { idleTimeoutMillis }
                    peer.tcpNoDelay = true
                    fun send(frame: EpsonFrame) {
                        peer.getOutputStream().write(EpsonFrameCodec.encode(frame))
                        synchronized(lock) {
                            current = current.copy(sent = current.sent + 1)
                            record("TX 0x${frame.opcode.toString(16)} len=${frame.declaredLength}")
                        }
                    }
                    greeting?.let { send(it()) }
                    val factory = synchronized(lock) { sessionFactory }
                    if (factory != null) {
                        val outgoing = java.util.concurrent.ArrayBlockingQueue<List<EpsonFrame>>(32)
                        fun abort() {
                            synchronized(lock) {
                                if (!peer.isClosed) {
                                    current = current.copy(lastError = "Asynchronous simulation command interrupted")
                                    record("Session interrupted; no successful completion")
                                }
                            }
                            peer.close()
                        }
                        writer = Thread({
                            try {
                                while (!peer.isClosed) outgoing.take().forEach { send(it) }
                            } catch (_: InterruptedException) {
                                Thread.currentThread().interrupt()
                            } catch (_: Exception) { abort() }
                        }, "Epson-simulation-writer").apply { isDaemon = true; start() }
                        session = factory({ batch ->
                            if (batch.isNotEmpty() && !peer.isClosed && !outgoing.offer(batch.toList())) abort()
                        }, ::abort)
                    }
                    while (!server.isClosed) {
                        val request = EpsonFrameCodec.read(peer.getInputStream(), maxPayload = 65536) ?: break
                        synchronized(lock) {
                            current = current.copy(received = current.received + 1, lastOpcode = request.opcode)
                            record("RX 0x${request.opcode.toString(16)} A=${request.fieldA} B=${request.fieldB} param=${request.parameter} len=${request.declaredLength}")
                        }
                        if (session != null) session.receive(request)
                        else handler(request).forEach { send(it) }
                    }
                } catch (error: Exception) {
                    synchronized(lock) {
                        if (!server.isClosed) {
                            current = current.copy(lastError = (error.message ?: error.javaClass.simpleName).take(300))
                            record("Session closed: ${current.lastError}")
                        }
                    }
                } finally {
                    peer.close()
                    writer?.interrupt()
                    session?.close()
                    writer?.join(1000)
                    synchronized(lock) {
                        if (client === peer) client = null
                        current = current.copy(peer = null)
                        record("TCP peer disconnected")
                    }
                }
            }
        }
    }

    override fun close() {
        val oldWorker = synchronized(lock) {
            listener?.close()
            client?.close()
            listener = null
            client = null
            current = current.copy(running = false, peer = null)
            worker.also { worker = null }
        }
        if (oldWorker !== Thread.currentThread()) oldWorker?.join(1000)
    }
}
