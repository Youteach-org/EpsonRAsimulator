package mx.youteachtk.epsonrasimulator.epson.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Native single-bit and byte-batch read I/O subset verified with the installed COM client on an
 * isolated, owned loopback endpoint. Call on the canonical runtime owner thread.
 * Null reads / false writes reject rather than acknowledge an unapplied change.
 * Word batches, batch writes and channel inventory remain outside this subset.
 */
class EpsonIoProtocol(
    private val nodeField: Int,
    private val readInput: (Int) -> Boolean?,
    private val readOutput: (Int) -> Boolean?,
    private val writeInput: (Int, Boolean) -> Boolean,
    private val writeOutput: (Int, Boolean) -> Boolean,
    private val readBytes: (Int, Int, Boolean) -> ByteArray? = { _, _, _ -> null }
) {
    init { require(nodeField in 0..65535) }

    fun respond(request: EpsonFrame): EpsonFrame? {
        if (request.opcode !in setOf(0x212L, 0x214L, 0x216L)) return null
        fun reject() = EpsonFrame(request.fieldA, nodeField, 0x66, 4660, 0, ByteArray(4))
        if (request.declaredLength != 0 || request.wireBody.size != 4 ||
            request.parameter !in 0L..0xffffffffL) return reject()
        val address = (request.parameter ushr 16).toInt()
        if (address !in 0..4095) return reject()
        val selector = (request.parameter and 0xffff).toInt()
        val data = ByteBuffer.wrap(request.wireBody).order(ByteOrder.LITTLE_ENDIAN).int
        if (request.opcode == 0x214L) {
            val count = selector and 0xff
            val namespace = selector ushr 8
            if (data != 0 || namespace !in listOf(2, 5) || count == 0 ||
                address !in 0..511 || count > 512 - address) return reject()
            // One range read must capture one canonical snapshot. Do not fall back
            // to independently sampled bit reads or silently pad unavailable data.
            val bytes = readBytes(address, count, namespace == 2) ?: return reject()
            if (bytes.size != count) return reject()
            return EpsonFrame(request.fieldA, nodeField, 0x215, count.toLong(), count,
                bytes.copyOf(maxOf(4, count)))
        }
        if (request.opcode == 0x212L) {
            if (data != 0) return reject()
            val value = when (selector) {
                2 -> readInput(address)
                5 -> readOutput(address)
                else -> return reject()
            } ?: return reject()
            return EpsonFrame(request.fieldA, nodeField, 0x213, 0, 0,
                byteArrayOf(if (value) 1 else 0, 0, 0, 0))
        }
        if (data != 0 && data != Int.MIN_VALUE) return reject()
        // Native SetIoBit/SetIoSW encode On in the high bit of the body DWORD.
        val applied = when (selector) {
            0x201 -> writeInput(address, data == Int.MIN_VALUE)
            0x501 -> writeOutput(address, data == Int.MIN_VALUE)
            else -> return reject()
        }
        if (!applied) return reject()
        return EpsonFrame(request.fieldA, nodeField, 0x65, 0, 0,
            byteArrayOf(0x16, 0x02, 0, 0))
    }
}
