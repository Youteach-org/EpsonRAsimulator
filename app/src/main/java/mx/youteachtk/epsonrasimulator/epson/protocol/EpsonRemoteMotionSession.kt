package mx.youteachtk.epsonrasimulator.epson.protocol

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

interface EpsonPeerSession : AutoCloseable {
    fun receive(frame: EpsonFrame)
}

/** Experimental literal Go JA subset using the shared simulator trajectory engine.
 * Dispatch serializes all runtime access on its owning thread. Emit must enqueue,
 * never block that thread. Full RC+ controller negotiation remains separate.
 */
class EpsonRemoteMotionSession(
    private val base: EpsonSimulationProtocol,
    private val commands: EpsonCommandProtocol,
    private val motion: EpsonJointMotionController,
    private val dispatch: (() -> Unit) -> Unit,
    private val emit: (List<EpsonFrame>) -> Unit,
    private val abort: () -> Unit,
    private val configuration: EpsonRobotConfigurationProtocol? = null,
    private val controllerState: EpsonControllerStateProtocol? = null,
    private val tasks: EpsonTaskStatusProtocol? = null,
    private val files: EpsonFileTransferProtocol? = null,
    private val programs: EpsonProgramProtocol? = null,
    private val io: EpsonIoProtocol? = null,
    private val points: EpsonPointEditorProtocol? = null
) : EpsonPeerSession {
    private val closed = AtomicBoolean(false)
    private val pending = AtomicInteger(0)
    private val console = EpsonConsoleRegistration(base.greeting().fieldB)
    private var ownsMotion = false // accessed only through dispatch

    override fun receive(frame: EpsonFrame) {
        if (closed.get()) return
        // Transport liveness must not wait behind UI-thread collision queries.
        // Only the observed, stateless heartbeat envelope bypasses runtime dispatch;
        // malformed frames and every command/state operation retain owner-thread order.
        // emit enqueues on the server's thread-safe bounded writer queue.
        if (frame.opcode == 0x10L && frame.fieldA == 0 && frame.declaredLength == 0 &&
            frame.wireBody.size == 4 && frame.parameter in setOf(1L, 4L)) {
            base.respond(frame)?.let { emit(listOf(it)) }
            return
        }
        if (pending.incrementAndGet() > 32) {
            pending.decrementAndGet()
            abort()
            return
        }
        dispatch {
            try { if (!closed.get()) process(frame) }
            finally { pending.decrementAndGet() }
        }
    }

    private fun process(request: EpsonFrame) {
        console.exchange(request)?.let { frames ->
            if (frames.isNotEmpty()) emit(frames)
            return
        }
        configuration?.respond(request)?.let { emit(listOf(it)); return }
        controllerState?.respond(request)?.let { emit(listOf(it)); return }
        tasks?.respond(request)?.let { emit(listOf(it)); return }
        points?.respond(request)?.let { emit(listOf(it)); return }
        files?.respond(request)?.let { emit(listOf(it)); return }
        programs?.respond(request)?.let { emit(listOf(it)); return }
        io?.respond(request)?.let { emit(listOf(it)); return }
        val text = commandText(request)
        val match = text?.let { GO_JA.matchEntire(it) }
        if (match == null) {
            emit(commands.exchange(request))
            return
        }
        val values = match.groupValues[1].split(',').map { it.trim().toDoubleOrNull() }
        fun reject() = emit(listOf(requireNotNull(base.respond(request))))
        if (ownsMotion || values.size != 6 || values.any { it == null || !it.isFinite() }) {
            reject(); return
        }
        val node = base.greeting().fieldB
        fun frame(a: Int, op: Long, body: ByteArray = ByteArray(4), length: Int = 0) =
            EpsonFrame(a, node, op, 0, length, body)
        val accepted = motion.start(values.filterNotNull(), 2000) { success ->
            if (!closed.get()) {
                if (success) {
                    ownsMotion = false
                    emit(listOf(frame(request.fieldA, 0x2f1, ByteArray(94), 94), frame(0, 0x2dc)))
                } else {
                    // An accepted command did not finish. Never fabricate its success record.
                    abort()
                }
            }
        }
        if (!accepted) { reject(); return }
        ownsMotion = true
        emit(listOf(frame(0, 0x2db), frame(request.fieldA, 0x2c0,
            byteArrayOf(request.opcode.toByte(), 2, 0, 0))))
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        dispatch {
            console.close()
            files?.close()
            points?.close()
            programs?.close()
            if (ownsMotion) { motion.cancel(); ownsMotion = false }
        }
    }

    private fun commandText(frame: EpsonFrame): String? {
        if (frame.opcode !in setOf(0x2bcL,0x2c8L) || frame.parameter !in setOf(1L, 0x01000001L, 0x00100001L, 0x01100001L)) return null
        if (frame.opcode == 0x2bcL && frame.parameter != 1L) return null
        val size = frame.declaredLength
        if (size !in 1..1024 || frame.wireBody.size != maxOf(4, size)) return null
        val bytes = frame.payload
        if (bytes.last() != 0.toByte() || bytes.dropLast(1).any { (it.toInt() and 255) !in 32..126 }) return null
        return bytes.dropLast(1).toByteArray().toString(Charsets.US_ASCII).trim()
    }

    private companion object {
        val GO_JA = Regex("Go\\s+JA\\s*\\(([^()]*)\\)", RegexOption.IGNORE_CASE)
    }
}
