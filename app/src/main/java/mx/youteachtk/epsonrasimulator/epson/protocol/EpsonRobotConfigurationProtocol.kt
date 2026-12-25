package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog
import mx.youteachtk.epsonrasimulator.domain.RobotDefinition
import mx.youteachtk.epsonrasimulator.runtime.io.IoLayout
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class EpsonRobotConfigurationSnapshot @JvmOverloads constructor(
    val robot: RobotDefinition,
    val name: String = "RA simulated robot",
    val serial: String = "RA-SIM-0001",
    val ioLayout: IoLayout = IoLayout(0..4095, 0..4095)
) {
    init {
        require(name.length in 1..32 && name.all { it.code in 32..126 })
        require(serial.length in 1..32 && serial.all { it.code in 32..126 })
        require(listOf(ioLayout.inputRange, ioLayout.outputRange).all { it.isEmpty() || it.last <= 4095 })
    }
}

/** Read-only model/configuration subset. Invoke on the runtime owner thread.
 * Never loads an Epson profile or modifies the active simulator definition.
 */
class EpsonRobotConfigurationProtocol(
    private val nodeField: Int,
    private val snapshot: () -> EpsonRobotConfigurationSnapshot?
) {
    init { require(nodeField in 0..65535) }

    fun respond(request: EpsonFrame): EpsonFrame? {
        if (request.opcode !in setOf(0xcbL,0xcfL,0x103L,0x88L,0xe8L,0x371L,0x33fL,0xd5L,0xdfL,0x279L,0xd2L,0x259L,0x220L)) return null
        fun reject() = EpsonFrame(request.fieldA,nodeField,0x66,4660,0,ByteArray(4))
        if (request.declaredLength != 0 || request.wireBody.size != 4) return reject()
        val current = snapshot() ?: return reject()
        if (current.robot.id != EpsonRobotCatalog.C4_A601S.id || current.robot.joints.size != 6) return reject()
        if (request.opcode == 0x220L) {
            val selector = ByteBuffer.wrap(request.wireBody).order(ByteOrder.LITTLE_ENDIAN).int
            // Installed native GetIoConfigration: option StandardIO=0, board 1,
            // direction 0=input / 1=output. Only one virtual standard bank exists.
            if (request.parameter != 0L || selector !in listOf(0x10000, 0x10001)) return reject()
            val range = if (selector == 0x10000) current.ioLayout.inputRange else current.ioLayout.outputRange
            val body = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(if (range.isEmpty()) 0 else range.first)
                .putInt(if (range.isEmpty()) 0 else range.last - range.first + 1)
                .putInt(0).array()
            return EpsonFrame(request.fieldA,nodeField,0x221,0,12,body)
        }
        if (request.opcode == 0x259L) {
            // SpelGetAccessMnp: robot number, not a capability bitmask.
            if (request.parameter != 0L) return reject()
            return EpsonFrame(request.fieldA,nodeField,0x25a,1,0,ByteArray(4))
        }
        if (request.opcode == 0xd2L) {
            // SpelGetRemoteIn / SpelGetRemoteOut select 2 / 5 in the high WORD.
            // This PC-controlled runtime has no remote signal assignments.
            // Reply parameter counts DWORD entries, not payload bytes.
            if (request.parameter !in setOf(2L shl 16,5L shl 16)) return reject()
            return EpsonFrame(request.fieldA,nodeField,0xd3,0,0,ByteArray(4))
        }
        if (request.opcode == 0xdfL) {
            if (request.parameter != 1L) return reject()
            // SpelGetJointExist: four WORDs: installed joints, manual brakes,
            // SFree support, mechanical calibration. Only six joints are present;
            // this virtual runtime has no physical brake/free/calibration service.
            val body = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            body.putShort(0,((1 shl current.robot.joints.size)-1).toShort())
            return EpsonFrame(request.fieldA,nodeField,0xe0,0,8,body.array())
        }
        if (request.opcode == 0xd5L) {
            val axis = ByteBuffer.wrap(request.wireBody).order(ByteOrder.LITTLE_ENDIAN).int
            if (request.parameter != 1L || axis !in 1..2) return reject()
            // SpelGetAdditionalSTAxis: fixed model-name area (256 bytes) then
            // joint type DWORD. No S/T axis is installed in the active model.
            return EpsonFrame(request.fieldA,nodeField,0xd6,0,260,ByteArray(260))
        }
        if (request.opcode == 0x279L) {
            if (request.parameter != 0L) return reject()
            // SpelGetGripperDefined: six DWORD flags per slot, fifteen slots per
            // robot. These are Epson function definitions, not the scene gripper.
            // No Epson gripper functions have been defined in this controller.
            val body = ByteArray(15*6*4)
            return EpsonFrame(request.fieldA,nodeField,0x27a,body.size.toLong(),body.size,body)
        }
        if (request.opcode == 0x33fL) {
            if (request.parameter !in 1L..16L) return reject()
            // SpelGetEncoder describes external conveyor encoder assignments,
            // not robot joint positions. No physical PG board/channel is assigned.
            return EpsonFrame(request.fieldA,nodeField,0x340,0,0,ByteArray(4))
        }
        if (request.opcode == 0x371L) {
            if (request.parameter !in 1001L..1008L) return reject()
            // SpelGetPCComPort: RC+ reads all eight slots even with none enabled.
            // The native API copies a fixed 48-byte record. No serial transport
            // is opened: enabled byte 11 and the 32-byte port name stay zero.
            val body = ByteBuffer.allocate(48).order(ByteOrder.LITTLE_ENDIAN)
            body.putInt(0,9600)
            body.put(4,8.toByte()) // 8N1; parity/stop/flow fields remain zero
            body.putInt(12,1000) // inactive setting, milliseconds
            return EpsonFrame(request.fieldA,nodeField,0x372,0,48,body.array())
        }
        if (request.opcode == 0x88L || request.opcode == 0xe8L) {
            if (request.parameter != 0L) return reject()
            if (request.opcode == 0x88L) {
                if (request.wireBody.any { it != 0.toByte() }) return reject()
                // Advertise the simulated standard bank so RC+ requests its
                // canonical ranges. No physical expansion boards are installed.
                val present = !current.ioLayout.inputRange.isEmpty() || !current.ioLayout.outputRange.isEmpty()
                return EpsonFrame(request.fieldA,nodeField,0x89,if (present) 1 else 0,
                    if (present) 4 else 0,ByteArray(4)) // StandardIO enum is 0
            }
            // Observed Program/PC console descriptor: native API reports PC (0).
            // Other control devices and control-device writes are unsupported.
            return EpsonFrame(request.fieldA,nodeField,0xe9,16,0,ByteArray(4))
        }
        if (request.opcode == 0x103L) {
            if (request.parameter !in 1L..4L) return reject()
            // One virtual drive unit backs the active robot's six axes.
            // Additional units are absent; this does not report motor power.
            val installed = request.parameter == 1L
            val mask = if (installed) (1 shl current.robot.joints.size) - 1 else 0
            val body = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(mask).array()
            return EpsonFrame(request.fieldA,nodeField,0x104,if (installed) 1 else 0,0,body)
        }
        if (request.opcode == 0xcfL) {
            if (request.parameter != 0L) return reject()
            val flags = IntArray(22)
            flags[2] = 1 // dryRun: this controller is always a local simulation
            flags[6] = 1 // virtualIO: SharedRuntime uses simulated signals
            flags[10] = 1 // acceptTeachMotorOff: teaching needs no physical motors
            flags[11] = 1 // teachMotorOff
            // Remaining Epson-specific preferences are not enabled. In particular,
            // scene collision detection is not an Epson collision-error service.
            val body = ByteBuffer.allocate(flags.size*4).order(ByteOrder.LITTLE_ENDIAN)
            flags.forEach { body.putInt(it) }
            return EpsonFrame(request.fieldA,nodeField,0xd0,flags.size.toLong(),body.capacity(),body.array())
        }
        if (request.parameter != 1L) return reject()
        val body = ByteBuffer.allocate(376).order(ByteOrder.LITTLE_ENDIAN)
        fun text(offset: Int, value: String) {
            val bytes = value.toByteArray(Charsets.US_ASCII)
            bytes.copyInto(body.array(),offset)
        }
        text(0,"C4-A601S") // identifier of the verified active RobotDefinition above
        text(256,current.name)
        text(296,current.serial)
        body.putInt(336,5) // native C4 manipulator type
        current.robot.joints.indices.forEach { index -> body.putInt(340+4*index,0x10000 or (index+1)) }
        // All string padding and unused additional-axis entries remain zero.
        return EpsonFrame(request.fieldA,nodeField,0xcc,1,body.capacity(),body.array())
    }
}
