package mx.youteachtk.epsonrasimulator.epson.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Live subset of controller status. No separate robot/trajectory state is stored. */
data class EpsonControllerStateSnapshot(val collisionStopped: Boolean)

/** Owner-thread query adapter. Only Program mode has a valid bit.
 * Signals, phase, TP, motor/power, calibration, home and remote-device status remain
 * unavailable. Program mode describes the existing direct-command interface;
 * it does not claim uploaded-program execution or a completed GUI bootstrap.
 */
class EpsonControllerStateProtocol(
    private val nodeField: Int,
    private val snapshot: () -> EpsonControllerStateSnapshot?
) {
    init { require(nodeField in 0..65535) }

    fun respond(request: EpsonFrame): EpsonFrame? {
        if (request.opcode != 0x1f4L) return null
        fun reject() = EpsonFrame(request.fieldA, nodeField, 0x66, 4660, 0, ByteArray(4))
        // Only the independently observed native client's full query is supported.
        if (request.parameter != 511L || request.declaredLength != 0 || request.wireBody.size != 4)
            return reject()
        val current = snapshot() ?: return reject()
        val body = ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN)
        body.putInt(0, 0x08) // valid operation mode only; safety signals are not modeled
        body.putShort(8, 3) // Program; public SetOprMode's enum is different
        if (current.collisionStopped) {
            // Own diagnostic, NOT an Epson collision error number. Never report
            // healthy state while SharedRuntime has a latched collision stop.
            body.putShort(22, 4660)
            body.put(28, 1) // robot 1; no specific joint is asserted
        }
        return EpsonFrame(request.fieldA, nodeField, 0x1f5, request.parameter, 32, body.array())
    }
}
