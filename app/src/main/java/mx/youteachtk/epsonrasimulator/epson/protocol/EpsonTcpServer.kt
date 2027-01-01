package mx.youteachtk.epsonrasimulator.epson.protocol


data class EpsonServerStatus(
    val running: Boolean = false,
    val port: Int = 0,
    val peer: String? = null,
    val received: Long = 0,
    val sent: Long = 0,
    val lastOpcode: Long? = null,
    val lastError: String? = null,
    val programError: String? = null,
    val transport: String = "USB",
    val receivedBytes: Long = 0,
    val sentBytes: Long = 0,
    val connections: Long = 0,
    val lastActivityMillis: Long? = null,
    val log: List<String> = emptyList()
)

/** Simulation-only stream server (loopback USB by default, explicit secure Bluetooth).
 * One peer at a time; bounded frames, idle timeout, bounded diagnostics, explicit stop.
 * The injected handler owns protocol policy. Unsupported requests close without fake success.
 */
class EpsonTcpServer(
    private val greeting: (() -> EpsonFrame)? = null,
    private val handler: (EpsonFrame) -> List<EpsonFrame>
) : AutoCloseable {
    private val lock = Any()
    private var listener: EpsonStreamListener? = null
    private var client: EpsonStreamPeer? = null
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

    /** Application diagnostics are separate from connection health and never alter the wire reply. */
    fun reportProgramDiagnostic(message: String?) = synchronized(lock) {
        val bounded=message?.take(300)?.map { if(it.isISOControl()) ' ' else it }?.joinToString("")
        current=current.copy(programError=bounded)
        if(bounded!=null) record("PROGRAM $bounded")
    }

    /** USB enumeration can precede opening RC+ by minutes. Keep the wait bounded
     * and explicit; ordinary callers retain the short timeout. */
    fun setIdleTimeoutMillis(timeout: Int) = synchronized(lock) {
        check(listener == null) { "Configure idle timeout before starting the server" }
        require(timeout in 100..300000) { "Idle timeout must be 100..300000 ms" }
        idleTimeoutMillis = timeout
    }

    fun start(port: Int = 10001): Int = startTransport { EpsonLoopbackListener(port) }

    /** Explicit transport selection only. A running listener must be stopped first. */
    fun startTransport(create: () -> EpsonStreamListener): Int = synchronized(lock) {
        check(startAllowed) { "Connection is available only while the app is visible" }
        check(listener == null) { "Stop the current transport before selecting another" }
        val socket = create()
        listener = socket
        current = EpsonServerStatus(running = true, port = socket.port, transport = socket.transport,
            log = listOf("SIMULATION • "+socket.transport+" listener started; no automatic fallback"))
        worker = Thread({ serve(socket) }, "Epson-simulation-transport").apply { isDaemon = true; start() }
        socket.port
    }

    fun setStartAllowed(allowed: Boolean) {
        synchronized(lock) { startAllowed = allowed }
        if (!allowed) close()
    }

    private fun record(message: String) {
        current = current.copy(log = (current.log + message.take(300)).takeLast(200))
    }

    private fun serve(server: EpsonStreamListener) {
        while (!server.isClosed) {
            val peer = try { server.accept() } catch (error: Exception) {
                synchronized(lock) {
                    if (listener === server && !server.isClosed) {
                        current = current.copy(running = false, lastError = error.message ?: "Listener interrupted")
                        record("Listener stopped; select Iniciar to retry")
                        runCatching { server.close() }
                        listener = null
                    }
                }
                break
            }
            val active = synchronized(lock) {
                if (listener !== server) false else {
                    client = peer
                    current = current.copy(peer = runCatching { peer.description }.getOrDefault("Connected peer"),
                        connections = current.connections + 1, lastError = null)
                    record("Peer accepted (not proof of RC+ negotiation)")
                    true
                }
            }
            if (!active) { runCatching { peer.close() }; break }
            run {
                var session: EpsonPeerSession? = null
                var writer: Thread? = null
                var invalidateSession: (() -> Unit)? = null
                var createSession: (() -> EpsonPeerSession)? = null
                try {
                    peer.setReadTimeout(synchronized(lock) { idleTimeoutMillis })
                    fun send(frame: EpsonFrame) {
                        val bytes = EpsonFrameCodec.encode(frame)
                        peer.output.write(bytes)
                        synchronized(lock) {
                            current = current.copy(sent = current.sent + 1, sentBytes = current.sentBytes + bytes.size, lastActivityMillis = System.currentTimeMillis())
                            record("TX 0x${frame.opcode.toString(16)} len=${frame.declaredLength}")
                        }
                    }
                    greeting?.let { send(it()) }
                    val factory = synchronized(lock) { sessionFactory }
                    if (factory != null) {
                        // RC+ can end its logical session without closing the USB/TCP
                        // stream. Fence every asynchronous callback and queued reply so
                        // the retired handler cannot affect its replacement.
                        val generationLock = Any()
                        var generation = Any()
                        data class ReplyBatch(val generation: Any, val frames: List<EpsonFrame>)
                        val outgoing = java.util.concurrent.ArrayBlockingQueue<ReplyBatch>(32)
                        invalidateSession = {
                            synchronized(generationLock) {
                                generation = Any()
                                outgoing.clear()
                            }
                        }
                        fun abort() {
                            synchronized(lock) {
                                if (!peer.isClosed) {
                                    current = current.copy(lastError = "Asynchronous simulation command interrupted")
                                    record("Session interrupted; no successful completion")
                                }
                            }
                            runCatching { peer.close() }
                        }
                        writer = Thread({
                            try {
                                while (!peer.isClosed) {
                                    val batch = outgoing.take()
                                    for (frame in batch.frames) {
                                        // Claim one frame before writing. A write already
                                        // in flight may finish, but later frames are fenced.
                                        val active = synchronized(generationLock) {
                                            batch.generation === generation && !peer.isClosed
                                        }
                                        if (!active) break
                                        send(frame)
                                    }
                                }
                            } catch (_: InterruptedException) {
                                Thread.currentThread().interrupt()
                            } catch (_: Exception) { abort() }
                        }, "Epson-simulation-writer").apply { isDaemon = true; start() }
                        createSession = {
                            val owner = synchronized(generationLock) { generation }
                            factory({ batch ->
                                synchronized(generationLock) {
                                    if (owner === generation && batch.isNotEmpty() && !peer.isClosed &&
                                        !outgoing.offer(ReplyBatch(owner, batch.toList()))) abort()
                                }
                            }, {
                                synchronized(generationLock) {
                                    if (owner === generation) abort()
                                }
                            })
                        }
                        session = createSession.invoke()
                    }
                    while (!server.isClosed) {
                        val request = EpsonFrameCodec.read(peer.input, maxPayload = 65536) ?: break
                        synchronized(lock) {
                            current = current.copy(received = current.received + 1, lastOpcode = request.opcode,
                                receivedBytes = current.receivedBytes + EpsonFrameCodec.encode(request).size, lastActivityMillis = System.currentTimeMillis())
                            record("RX 0x${request.opcode.toString(16)} A=${request.fieldA} B=${request.fieldB} param=${request.parameter} len=${request.declaredLength}")
                        }
                        if (session != null && EpsonSimulationProtocol.isSessionDisconnect(request)) {
                            // Invalidate before close: cancellation may synchronously
                            // emit or abort. close dispatches owner-thread cleanup before
                            // any requests reach the newly created handler.
                            invalidateSession?.invoke()
                            val retired = session
                            session = null
                            retired.close()
                            session = requireNotNull(createSession).invoke()
                            synchronized(lock) {
                                record("Logical session ended; stream and simulation state retained")
                            }
                        } else if (session != null) session.receive(request)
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
                    invalidateSession?.invoke()
                    runCatching { peer.close() }
                    writer?.interrupt()
                    runCatching { session?.close() }
                    runCatching { writer?.join(1000) }
                    synchronized(lock) {
                        if (client === peer) {
                            client = null
                            current = current.copy(peer = null)
                            record("Peer disconnected; simulation state retained; no replay")
                        }
                    }
                }
            }
        }
    }

    override fun close() {
        val oldWorker = synchronized(lock) {
            runCatching { listener?.close() }
            runCatching { client?.close() }
            listener = null
            client = null
            current = current.copy(running = false, peer = null)
            worker.also { worker = null }
        }
        if (oldWorker !== Thread.currentThread()) oldWorker?.join(1000)
    }
}
