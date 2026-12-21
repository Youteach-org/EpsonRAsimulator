package mx.youteachtk.epsonrasimulator.epson.protocol

/** Verified literal Print exchange only. No motion or project execution is acknowledged.
 * Executor must be a bounded, side-effect-free evaluator; null means unsupported.
 */
class EpsonCommandProtocol(
    private val base: EpsonSimulationProtocol,
    private val executePrint: ((String) -> String?)? = null
) {
    fun exchange(request: EpsonFrame): List<EpsonFrame> {
        if (request.opcode !in setOf(0x2bcL,0x2c8L)) return listOfNotNull(base.respond(request))
        fun reject() = listOf(requireNotNull(base.respond(request)))
        if (request.opcode == 0x2bcL && request.parameter != 1L) return reject()
        if (request.parameter !in setOf(1L, 0x01000001L, 0x00100001L, 0x01100001L)) return reject()
        val size = request.declaredLength
        if (size !in 1..1024 || request.wireBody.size != maxOf(4, size)) return reject()
        val bytes = request.payload
        if (bytes.last() != 0.toByte() || bytes.dropLast(1).any { (it.toInt() and 255) !in 32..126 }) return reject()
        val text = bytes.dropLast(1).toByteArray().toString(Charsets.US_ASCII).trim()
        if (!text.equals("print", true) && !text.startsWith("print ", true)) return reject()
        val output = executePrint?.invoke(text) ?: return reject()
        if (output.length > 4096 || output.any { it.code !in 32..126 }) return reject()
        val argument = text.drop(5).trim()
        val prefix = if (argument.isNotEmpty() && !argument.startsWith('"')) " " else ""
        val printBody = (prefix + output + "\r\n\u0000").toByteArray(Charsets.US_ASCII)
        val node = base.greeting().fieldB
        fun frame(a: Int, op: Long, parameter: Long = 0, body: ByteArray = ByteArray(4), length: Int = 0) =
            EpsonFrame(a, node, op, parameter, length, body)
        // Construct only after successful evaluation. The 94-byte zero result is the
        // observed normal-completion record, verified through EndAsyncCmdEvent.
        return listOf(
            frame(0, 0x2db),
            frame(request.fieldA, 0x2c0, body = byteArrayOf(request.opcode.toByte(), 2, 0, 0)),
            frame(request.fieldA, 0x2f3, 65665, printBody.copyOf(maxOf(4, printBody.size)), printBody.size),
            frame(request.fieldA, 0x2f1, body = ByteArray(94), length = 94),
            frame(0, 0x2dc)
        )
    }
}
