package mx.youteachtk.epsonrasimulator.epson.protocol

/** Experimentally verified subset, NOT a complete RC+ controller.
 * 0x66/parameter was verified through installed SpelGetControllerVer on loopback.
 * 4660 is our diagnostic failure number, not a claimed Epson-defined error meaning.
 * No motion, configuration, compiled program or pose response is fabricated.
 */
class EpsonSimulationProtocol(
    private val nodeField: Int,
    private val version: () -> String = { "RA SIMULATION 0.1" }
) {
    init { require(nodeField in 0..65535) }

    /** Observed greeting profile; only validated with the isolated Ethernet COM probe. */
    fun greeting() = EpsonFrame(0, nodeField, 0x0f, 2, 0, byteArrayOf(0xdc.toByte(), 5, 0, 0))

    fun respond(request: EpsonFrame): EpsonFrame? {
        if (request.opcode == 0x10L && request.declaredLength == 0 && request.parameter in listOf(1L, 4L)) {
            // Observe only. We do not claim full keepalive/watchdog semantics yet.
            return null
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
