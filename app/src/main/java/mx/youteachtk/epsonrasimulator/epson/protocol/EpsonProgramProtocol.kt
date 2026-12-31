package mx.youteachtk.epsonrasimulator.epson.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder
import mx.youteachtk.epsonrasimulator.runtime.RuntimeSubscription
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus

/** Owner-thread adapter for the verified source-program lifecycle subset. */
class EpsonProgramProtocol(private val node: Int, private val programs: EpsonSourceProgramController,
    private val diagnostic: (String?) -> Unit = {},
    private val emit: (List<EpsonFrame>) -> Unit = {}) : AutoCloseable {
    private var closed=false
    private var subscription: RuntimeSubscription? = null
    private var pointSaveSubscription: RuntimeSubscription? = null
    private var previous: TaskStatus? = null
    private var runState: Int? = null
    init { require(node in 0..65535) }
    private fun observe() {
        if(subscription != null || closed) return
        pointSaveSubscription=programs.observePointSaves(this) {name ->
            val bytes=(name+"\u0000").toByteArray(Charsets.US_ASCII)
            if(!closed) emit(listOf(EpsonFrame(0,node,0x2fa,1,bytes.size,bytes.copyOf(maxOf(4,bytes.size)))))
        }
        subscription=programs.observe(this) { slot,task ->
            val status=task.status
            if(status == TaskStatus.READY) return@observe
            if(status!=previous && status==TaskStatus.ABORTED && task.failureMessage!=null)
                diagnostic("Execution: ${task.failureMessage}")
            val frames=mutableListOf<EpsonFrame>()
            fun event(op: Long, parameter: Long, body: ByteArray, length: Int=0) =
                EpsonFrame(0,node,op,parameter,length,body)
            val wasTerminal=previous == null || previous in setOf(TaskStatus.FINISHED,TaskStatus.ABORTED)
            if(wasTerminal && status in setOf(TaskStatus.RUNNING,TaskStatus.WAITING)) {
                // Native TaskEvent(Started): bounded name, normal type (zero), UTC FILETIME.
                // Reserved/source fields are zero, never copied from a reference capture.
                val body=ByteBuffer.allocate(212).order(ByteOrder.LITTLE_ENDIAN)
                task.program.displayName.take(64).toByteArray(Charsets.US_ASCII).copyInto(body.array())
                body.putLong(204,(System.currentTimeMillis()+11644473600000L)*10000L)
                frames.add(event(0x2ef,(slot.toLong() shl 16) or 1,body.array(),212))
            } else if(status != previous && status in setOf(TaskStatus.FINISHED,TaskStatus.ABORTED)) {
                frames.add(event(0x2ef,(slot.toLong() shl 16) or if(status==TaskStatus.FINISHED) 3L else 2L,
                    byteArrayOf(1,0,0,0)))
            }
            val current=when(status) {
                TaskStatus.RUNNING,TaskStatus.WAITING -> 2
                TaskStatus.HALTED,TaskStatus.PAUSED -> 3
                else -> 1
            }
            if(current != runState) frames.add(event(0x2ee,1,byteArrayOf(current.toByte(),0,0,0)))
            previous=status; runState=current
            if(frames.isNotEmpty()) emit(frames)
        }
    }
    fun respond(request: EpsonFrame): EpsonFrame? {
        if (request.opcode !in setOf(0x15eL,0x15fL,0x16bL,0x193L,0x194L,0x195L,0x196L,0x19cL,0x19dL,0x1c2L,0x1c3L,0x1c4L,0x1c5L)) return null
        fun reply(op: Long, parameter: Long=0, body: ByteArray=ByteArray(4)) = EpsonFrame(request.fieldA,node,op,parameter,0,body)
        fun reject() = reply(0x66,4660)
        fun ack() = reply(0x65,body=ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(request.opcode.toInt()).array())
        if (closed || request.declaredLength < 0 || request.wireBody.size != maxOf(4,request.declaredLength)) return reject()
        observe()
        if (request.opcode in setOf(0x194L,0x195L,0x196L,0x19cL,0x19dL)) {
            if (request.declaredLength != 0) return reject()
            if (request.opcode == 0x19cL) return if(request.parameter in 1L..100L && programs.setSpeedFactor(request.parameter.toInt())) ack() else reject()
            // RC+ Run/Detener uses AbortAll(1); the native isolated probe also
            // supports AbortAll(0). Both cancel our single owned normal task.
            if (request.parameter != 0L && !(request.opcode == 0x195L && request.parameter == 1L)) return reject()
            if (request.opcode == 0x19dL) return reply(0x19e,programs.speedFactor.toLong())
            val control=when(request.opcode) {
                0x194L -> EpsonTaskControl.PAUSE
                0x196L -> EpsonTaskControl.RESUME
                else -> EpsonTaskControl.ABORT
            }
            return if(programs.controlAll(this,control)) ack() else reject()
        }
        if (request.opcode == 0x193L) {
            // RC+ Run window uses SpelRunRemote(0) for main, not SpelStartTask.
            // Other numbered entry points are not mapped by this source subset.
            if (request.parameter != 0L || request.declaredLength != 0) return reject()
            return if (programs.start(this,"main",resetGlobals=true)) ack() else reject()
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
        if (request.opcode in setOf(0x15eL,0x15fL,0x16bL)) {
            if (request.parameter != 0L) return reject()
            if (request.opcode == 0x16bL) return reply(0x16c,if(programs.isOpen) 1 else 0)
            if (request.opcode == 0x15fL) return if(programs.closeProject()) ack() else reject()
            val opened=programs.open()
            diagnostic(if(opened) null else "Project rejected: ${programs.lastOpenError ?: "Unsupported project"}")
            return if(opened) ack() else reject()
        }
        if (request.parameter !in 1L..32L) return reject()
        val operation=when(request.opcode) {
            0x1c3L -> EpsonTaskControl.HALT
            0x1c4L -> EpsonTaskControl.RESUME
            else -> EpsonTaskControl.ABORT
        }
        return if (programs.control(this,request.parameter.toInt(),operation)) ack() else reject()
    }
    override fun close() { if (!closed) { closed=true; subscription?.cancel(); subscription=null; pointSaveSubscription?.cancel();pointSaveSubscription=null; programs.disconnect(this) } }
}
