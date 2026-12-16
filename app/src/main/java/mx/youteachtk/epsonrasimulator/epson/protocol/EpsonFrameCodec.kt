package mx.youteachtk.epsonrasimulator.epson.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.io.InputStream
import java.io.EOFException

/** Offline decoder for the observed RC+ 7.5.3 virtual-controller TCP framing.
 * Header fields A/B and parameter remain semantically unverified.
 * No network connections, commands or physical robot control are implemented.
 */
data class EpsonFrame(val fieldA: Int, val fieldB: Int, val opcode: Long,
                      val parameter: Long, val declaredLength: Int, val wireBody: ByteArray) {
    val payload: ByteArray get() = wireBody.copyOfRange(0, declaredLength)
    fun poseOrNull(): CartesianPose? {
        if (opcode != 0x0229L || declaredLength < 48) return null
        val b = ByteBuffer.wrap(wireBody).order(ByteOrder.LITTLE_ENDIAN)
        return CartesianPose(b.double,b.double,b.double,b.double,b.double,b.double)
    }
}
data class CartesianPose(val x: Double,val y: Double,val z: Double,
                         val u: Double,val v: Double,val w: Double)

object EpsonFrameCodec {
    const val HEADER = 16
    const val MAX_PAYLOAD = 16 * 1024 * 1024 // local parser guard, not protocol limit
    /** Returns null only at clean end of stream; truncated frames are rejected. */
    fun read(input: InputStream, maxPayload: Int = MAX_PAYLOAD): EpsonFrame? {
        require(maxPayload in 0..MAX_PAYLOAD)
        val first = input.read()
        if (first < 0) return null
        val header = ByteArray(HEADER)
        header[0] = first.toByte()
        readFully(input, header, 1, HEADER - 1)
        val b = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val a = b.short.toInt() and 0xffff
        val id = b.short.toInt() and 0xffff
        val op = b.int.toLong() and 0xffffffffL
        val param = b.int.toLong() and 0xffffffffL
        val len = b.int.toLong() and 0xffffffffL
        require(len <= maxPayload) { "Unsupported frame length: $len" }
        val body = ByteArray(maxOf(4, len.toInt()))
        readFully(input, body, 0, body.size)
        return EpsonFrame(a,id,op,param,len.toInt(),body)
    }
    fun encode(frame: EpsonFrame): ByteArray {
        require(frame.fieldA in 0..65535 && frame.fieldB in 0..65535)
        require(frame.opcode in 0..0xffffffffL && frame.parameter in 0..0xffffffffL)
        require(frame.declaredLength in 0..MAX_PAYLOAD)
        require(frame.wireBody.size == maxOf(4, frame.declaredLength))
        return ByteBuffer.allocate(HEADER + frame.wireBody.size).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(frame.fieldA.toShort()).putShort(frame.fieldB.toShort())
            .putInt(frame.opcode.toInt()).putInt(frame.parameter.toInt())
            .putInt(frame.declaredLength).put(frame.wireBody).array()
    }
    private fun readFully(input: InputStream, data: ByteArray, start: Int, count: Int) {
        var pos = start
        val end = start + count
        while (pos < end) {
            val n = input.read(data,pos,end-pos)
            if (n < 0) throw EOFException("Truncated Epson frame")
            if (n == 0) {
                val next = input.read()
                if (next < 0) throw EOFException("Truncated Epson frame")
                data[pos++] = next.toByte()
            } else pos += n
        }
    }
}
