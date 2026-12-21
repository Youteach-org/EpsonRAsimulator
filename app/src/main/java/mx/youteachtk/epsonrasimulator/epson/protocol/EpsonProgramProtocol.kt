package mx.youteachtk.epsonrasimulator.epson.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Owner-thread adapter for the verified source-program lifecycle subset. */
class EpsonProgramProtocol(private val node: Int, private val programs: EpsonSourceProgramController) : AutoCloseable {
    private var closed=false
    init { require(node in 0..65535) }
    fun respond(request: EpsonFrame): EpsonFrame? {
        if (request.opcode !in setOf(0x15eL,0x16bL,0x193L,0x1c2L,0x1c3L,0x1c4L,0x1c5L)) return null
        fun reply(op: Long, parameter: Long=0, body: ByteArray=ByteArray(4)) = EpsonFrame(request.fieldA,node,op,parameter,0,body)
        fun reject() = reply(0x66,4660)
        fun ack() = reply(0x65,body=ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(request.opcode.toInt()).array())
        if (closed || request.declaredLength < 0 || request.wireBody.size != maxOf(4,request.declaredLength)) return reject()
        if (request.opcode == 0x193L) {
            // RC+ Run window uses SpelRunRemote(0) for main, not SpelStartTask.
            // Other numbered entry points are not mapped by this source subset.
            if (request.parameter != 0L || request.declaredLength != 0) return reject()
            return if (programs.start(this,"main")) ack() else reject()
        }
        if (request.opcode == 0x1c2L) {
            if (request.parameter != 0L || request.declaredLength !in 2..65) return reject()
            val bytes=request.payload
            if (bytes.last() != 0.toByte()) return reject()
            val function=bytes.dropLast(1).toByteArray().toString(Charsets.US_ASCII)
            if (!Regex("[A-Za-z_][A-Za-z0-9_]{0,63}").matches(function)) return reject()
            return if (programs.start(this,function)) ack() else reject()
        }
        if (request.declaredLength != 0) return reject()
        if (request.opcode in setOf(0x15eL,0x16bL)) {
            if (request.parameter != 0L) return reject()
            if (request.opcode == 0x16bL) return reply(0x16c,if(programs.isOpen) 1 else 0)
            return if (programs.open()) ack() else reject()
        }
        if (request.parameter !in 1L..32L) return reject()
        val operation=when(request.opcode) {
            0x1c3L -> EpsonTaskControl.HALT
            0x1c4L -> EpsonTaskControl.RESUME
            else -> EpsonTaskControl.ABORT
        }
        return if (programs.control(this,request.parameter.toInt(),operation)) ack() else reject()
    }
    override fun close() { if (!closed) { closed=true; programs.disconnect(this) } }
}
