package mx.youteachtk.epsonrasimulator.epson.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class EpsonPositionMode { CARTESIAN, JOINT_ANGLES, PULSES }

/** Verified request prefix; remaining 32 bytes are opaque, NOT a second pose.
 * Native probes vary those bytes even when the five public arguments are unchanged.
 */
class EpsonPositionQuery private constructor(
    val robot: Int, val arm: Int, val tool: Int, val local: Int,
    val mode: EpsonPositionMode, private val tail: ByteArray
) {
    val opaqueTail: ByteArray get() = tail.copyOf()

    companion object {
        fun decode(frame: EpsonFrame): EpsonPositionQuery {
            require(frame.opcode == 0x228L && frame.parameter == 0L)
            require(frame.declaredLength == 42 && frame.wireBody.size == 42)
            val input = ByteBuffer.wrap(frame.wireBody).order(ByteOrder.LITTLE_ENDIAN)
            fun unsignedShort() = input.short.toInt() and 0xffff
            val robot = unsignedShort()
            val arm = unsignedShort()
            val tool = unsignedShort()
            val local = unsignedShort()
            val mode = unsignedShort()
            require(mode in 0..2) { "Unverified Epson position display mode" }
            return EpsonPositionQuery(robot, arm, tool, local, EpsonPositionMode.entries[mode],
                frame.wireBody.copyOfRange(10, 42))
        }
    }
}

/** Codes are preserved numerically. RC+ interprets code 2 as Lefty/Below/Flip.
 * Joint flags are not joint angles; their order on the wire differs from RC+'s point object.
 */
data class EpsonCartesianConfiguration(
    val handCode: Double, val elbowCode: Double, val wristCode: Double,
    val j1Flag: Double, val j2Flag: Double, val j4Flag: Double, val j6Flag: Double,
    val j1Angle: Double, val j4Angle: Double
)

/** Context-dependent decoder only. Does not synthesize a successful controller reply.
 * Display mode comes from the correlated request, never from opcode 0x229 alone.
 */
class EpsonPositionReply private constructor(
    val mode: EpsonPositionMode, private val values: List<Double>
) {
    val uninterpretedLastValue: Double get() = values[18]
    fun rawValues(): List<Double> = values.toList()

    fun cartesianOrNull(): CartesianPose? = if (mode == EpsonPositionMode.CARTESIAN)
        CartesianPose(values[0], values[1], values[2], values[3], values[4], values[5]) else null

    fun jointAnglesOrNull(): List<Double>? =
        if (mode == EpsonPositionMode.JOINT_ANGLES) values.take(6) else null

    fun pulsesOrNull(): List<Double>? =
        if (mode == EpsonPositionMode.PULSES) values.take(9) else null

    fun cartesianConfigurationOrNull(): EpsonCartesianConfiguration? =
        if (mode == EpsonPositionMode.CARTESIAN) EpsonCartesianConfiguration(
            values[9], values[10], values[11], values[15], values[14], values[13], values[12],
            values[16], values[17]) else null

    companion object {
        fun decode(query: EpsonPositionQuery, frame: EpsonFrame): EpsonPositionReply {
            require(frame.opcode == 0x229L && frame.parameter == 0L)
            require(frame.declaredLength == 152 && frame.wireBody.size == 152)
            val input = ByteBuffer.wrap(frame.wireBody).order(ByteOrder.LITTLE_ENDIAN)
            val values = List(19) { input.double }
            require(values.all(Double::isFinite)) { "Non-finite Epson position reply" }
            return EpsonPositionReply(query.mode, values)
        }
    }
}
