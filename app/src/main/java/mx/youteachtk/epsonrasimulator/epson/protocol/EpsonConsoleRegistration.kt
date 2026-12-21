package mx.youteachtk.epsonrasimulator.epson.protocol

/** Per-peer console/channel registration, verified with an isolated C4 reference.
 * An acknowledgement registers a console only. It does not claim that robot
 * configuration, controller identity or program execution is implemented.
 * Calls are serialized by EpsonRemoteMotionSession on the runtime owner thread.
 */
class EpsonConsoleRegistration(private val nodeField: Int) : AutoCloseable {
    data class Registration(val startMode: Int, val consoleFlags: Int, val clientVersion: Long? = null)
    private val channels = mutableMapOf<Int, Registration>()
    private var closed = false
    init { require(nodeField in 0..65535) }
    val registered: Boolean get() = channels.isNotEmpty()
    fun registration(channel: Int): Registration? = channels[channel]

    /** null means this opcode belongs to another handler; empty means one-way. */
    fun exchange(request: EpsonFrame): List<EpsonFrame>? {
        if (request.opcode !in setOf(0xa8L, 0xb3L, 0xadL)) return null
        fun reject() = listOf(EpsonFrame(request.fieldA,nodeField,0x66,4660,0,ByteArray(4)))
        fun acknowledge() = listOf(EpsonFrame(request.fieldA,nodeField,0x65,0,0,
            ByteArray(4) { (request.opcode ushr (8 * it)).toByte() }))
        if (closed || request.fieldA !in 1..65535 || request.parameter !in 0..0xffffffffL ||
            request.declaredLength != 0 || request.wireBody.size != 4) return reject()
        if (request.opcode == 0xadL) {
            // SpelGetPcWaitStatus: no PC-wait operation exists in this simulator.
            // This is not motion completion or a promise of full GUI readiness.
            if (request.fieldA !in channels || request.parameter != 0L ||
                request.wireBody.any { it != 0.toByte() }) return reject()
            return listOf(EpsonFrame(request.fieldA,nodeField,0xae,0,0,ByteArray(4)))
        }
        if (request.opcode == 0xb3L) {
            val current = channels[request.fieldA] ?: return reject()
            if (request.parameter == 0L || request.wireBody.any { it != 0.toByte() }) return reject()
            channels[request.fieldA] = current.copy(clientVersion=request.parameter)
            return acknowledge()
        }
        val action = (request.parameter and 0xffff).toInt()
        val startMode = (request.parameter ushr 16).toInt()
        val flags = request.wireBody.foldIndexed(0) { index, value, byte ->
            value or ((byte.toInt() and 255) shl (8 * index)) }
        when (action) {
            1 -> {
                // Only profiles observed from native RC+ and the reference probe.
                if ((startMode to flags) !in setOf(0 to 1, 0 to 0x100, 0 to 0x8000, 1 to 8, 3 to 8) ||
                    (request.fieldA !in channels && channels.size >= 16)) return reject()
                channels[request.fieldA] = Registration(startMode,flags)
                return acknowledge()
            }
            2 -> {
                val current = channels[request.fieldA] ?: return reject()
                if (startMode != 0 || flags != 0x309) return reject()
                channels[request.fieldA] = current.copy(consoleFlags=flags)
                return emptyList()
            }
            0 -> {
                if (startMode != 0 || flags !in setOf(0,1,8,0x100,0x8000,0x309)) return reject()
                channels.remove(request.fieldA)
                return emptyList()
            }
            else -> return reject()
        }
    }

    override fun close() { channels.clear(); closed = true }
}
