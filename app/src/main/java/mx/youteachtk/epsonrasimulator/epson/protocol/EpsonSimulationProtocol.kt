package mx.youteachtk.epsonrasimulator.epson.protocol

data class EpsonSimulationIdentity(
    val name: String = "Epson RA Simulator",
    val serial: String = "RA-SIM-0001",
    val robotCount: Int = 1
) {
    init {
        require(name.length in 1..64 && name.all { it.code in 32..126 })
        require(serial.length in 1..64 && serial.all { it.code in 32..126 })
        require(robotCount in 0..1) { "Only the single-robot simulator is supported" }
    }
}

/** Experimentally verified subset, NOT a complete RC+ controller.
 * 0x66/parameter was verified through installed SpelGetControllerVer on loopback.
 * 4660 is our diagnostic failure number, not a claimed Epson-defined error meaning.
 * No motion, configuration, compiled program or pose response is fabricated.
 */
class EpsonSimulationProtocol(
    private val nodeField: Int,
    private val identity: () -> EpsonSimulationIdentity = { EpsonSimulationIdentity() },
    private val clockMillis: () -> Long = { System.nanoTime() / 1_000_000 },
    private val version: () -> String = { "RA SIMULATION 0.1" }
) {
    init { require(nodeField in 0..65535) }

    /** Observed greeting profile; only validated with the isolated Ethernet COM probe. */
    fun greeting() = EpsonFrame(0, nodeField, 0x0f, 2, 0, byteArrayOf(0xdc.toByte(), 5, 0, 0))

    fun respond(request: EpsonFrame): EpsonFrame? {
        if (request.parameter == 0L && request.declaredLength == 0 &&
            request.opcode in listOf(0x73L, 0x78L, 0xfbL)) {
            val current = identity()
            if (request.opcode == 0xfbL) return EpsonFrame(
                request.fieldA, nodeField, 0xfc, current.robotCount.toLong(), 0, ByteArray(4))
            val text = if (request.opcode == 0x73L) current.name else current.serial
            val body = (text + '\u0000').toByteArray(Charsets.US_ASCII)
            return EpsonFrame(request.fieldA, nodeField, request.opcode + 1, 0,
                body.size, body.copyOf(maxOf(4, body.size)))
        }
        if (request.opcode == 0x10L && request.fieldA == 0 &&
            request.declaredLength == 0 && request.wireBody.size == 4) {
            if (request.parameter == 4L) return null
            if (request.parameter == 1L) {
                // Observed timestamp probe; this is not a command acknowledgement.
                val body = request.wireBody.copyOf()
                if (body.all { it == 0.toByte() }) {
                    val tick = clockMillis()
                    for (index in body.indices) body[index] = (tick ushr (8 * index)).toByte()
                }
                return EpsonFrame(0, nodeField, 0x10, 2, 0, body)
            }
        }
        if (request.opcode == 0x70L && request.parameter == 1L && request.declaredLength == 0) {
            val text = version()
            require(text.length in 1..64 && text.all { it.code in 32..126 }) { "Invalid simulation version" }
            val body = (text + '\u0000').toByteArray(Charsets.US_ASCII)
            return EpsonFrame(request.fieldA, nodeField, 0x71, 0, body.size, body.copyOf(maxOf(4, body.size)))
        }
        return EpsonFrame(request.fieldA, nodeField, 0x66, 4660, 0, ByteArray(4))
    }
}
