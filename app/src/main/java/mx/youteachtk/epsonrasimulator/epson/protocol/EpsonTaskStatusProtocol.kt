package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.task.*
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Read-only RC70 task-state projection. Invoke on the runtime owner thread.
 * Task numbers follow canonical load order, which remains stable until project
 * replacement. No shadow execution state or captured task table is maintained.
 * Source-file metadata and wall-clock start time are unavailable and remain zero.
 * This does not implement task-control commands or uploaded SPEL programs.
 */
class EpsonTaskStatusProtocol(
    private val nodeField: Int,
    private val snapshot: () -> TaskRuntimeState?
) {
    init { require(nodeField in 0..65535) }

    fun respond(request: EpsonFrame): EpsonFrame? {
        if (request.opcode != 0x23cL) return null
        fun reject() = EpsonFrame(request.fieldA,nodeField,0x66,4660,0,ByteArray(4))
        if (request.parameter !in setOf(1L,2L) || request.declaredLength != 0 || request.wireBody.size != 4)
            return reject()
        val current = snapshot() ?: return reject()
        if (current.order.size > 32) return reject() // never hide excess tasks
        val records: List<Pair<Int,SimTaskState?>> = if (request.parameter == 1L) {
            SLOT_IDS.mapIndexed { index, slot -> slot to current.order.getOrNull(index)
                ?.takeIf { index < 32 }?.let { current.tasks.getValue(it) } }
        } else {
            current.order.mapIndexed { index,id -> index+1 to current.tasks.getValue(id) }
                .filter { (_,task) -> task.status in ACTIVE }
        }
        val size = records.size * RECORD_BYTES
        val body = ByteBuffer.allocate(maxOf(4,size)).order(ByteOrder.LITTLE_ENDIAN)
        records.forEachIndexed { index,(slot,task) ->
            val at=index*RECORD_BYTES
            body.putInt(at+69,slot)
            if (task != null) {
                val name=task.program.displayName.take(64).map { if (it.code in 32..126) it else '?' }
                    .joinToString("").toByteArray(Charsets.US_ASCII)
                name.copyInto(body.array(),at)
                val state = when(task.status) {
                    TaskStatus.READY -> 0
                    TaskStatus.RUNNING -> 1
                    TaskStatus.ABORTED -> 2
                    TaskStatus.FINISHED -> 3
                    TaskStatus.HALTED -> 5
                    TaskStatus.PAUSED -> 6
                    TaskStatus.WAITING -> 10
                }
                body.put(at+73,state.toByte())
            }
            // Name terminator, normal task type, unavailable source metadata and
            // unspecified FILETIME are zero. Unused slots have Quit state (0).
        }
        return EpsonFrame(request.fieldA,nodeField,0x23d,records.size.toLong(),size,body.array())
    }

    private companion object {
        const val RECORD_BYTES=87
        val SLOT_IDS=(1..32).toList()+(65..80).toList()+(257..267).toList()
        val ACTIVE=setOf(TaskStatus.RUNNING,TaskStatus.WAITING,TaskStatus.PAUSED,TaskStatus.HALTED)
    }
}
