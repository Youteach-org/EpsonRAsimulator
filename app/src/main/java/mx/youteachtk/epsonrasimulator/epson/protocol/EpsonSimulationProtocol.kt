package mx.youteachtk.epsonrasimulator.epson.protocol

data class EpsonSimulationIdentity(
    val name: String = "Epson RA Simulator",
    val serial: String = "RA-SIM-0001",
    val robotCount: Int = 1,
    val macAddress: String = "02-00-00-00-00-01"
) {
    init {
        require(name.length in 1..64 && name.all { it.code in 32..126 })
        require(serial.length in 1..64 && serial.all { it.code in 32..126 })
        require(macAddress.matches(Regex("[0-9A-Fa-f]{2}(-[0-9A-Fa-f]{2}){5}")))
        require(macAddress.take(2).toInt(16) and 3 == 2) { "Simulation MAC must be locally administered unicast" }
        require(robotCount in 0..1) { "Only the single-robot simulator is supported" }
    }
}

/** Experimentally verified subset, NOT a complete RC+ controller.
 * 0x66/parameter was verified through installed SpelGetControllerVer on loopback.
 * 4660 is our diagnostic failure number, not a claimed Epson-defined error meaning.
 * No motion, configuration, compiled program or pose response is fabricated.
 */
class EpsonSimulationProtocol(
    private val nodeField: Int,
    private val identity: () -> EpsonSimulationIdentity = { EpsonSimulationIdentity() },
    private val clockMillis: () -> Long = { System.nanoTime() / 1_000_000 },
    private val version: () -> String = { EpsonProtocolVersions.CONTROLLER_FEATURE_LEVEL }
) {
    init { require(nodeField in 0..65535) }
    // FILETIME is UTC in 100 ns ticks since 1601. This is a controller-local
    // clock; synchronization never calls an OS time-setting API.
    @Volatile private var controllerClock =
        (System.currentTimeMillis()*10000L + 116444736000000000L) to clockMillis()

    /** Observed greeting profile; also used by native RC+ USB session start. */
    fun greeting() = EpsonFrame(0, nodeField, 0x0f, 2, 0, byteArrayOf(0xdc.toByte(), 5, 0, 0))

    fun respond(request: EpsonFrame): EpsonFrame? {
        if (request.opcode == 0x7fL || request.opcode == 0x80L) {
            fun rejectDate() = EpsonFrame(request.fieldA,nodeField,0x66,4660,0,ByteArray(4))
            if (request.parameter != 0L) return rejectDate()
            if (request.opcode == 0x7fL) {
                if (request.declaredLength != 180 || request.wireBody.size != 180) return rejectDate()
                val ticks=java.nio.ByteBuffer.wrap(request.wireBody).order(java.nio.ByteOrder.LITTLE_ENDIAN).long
                if (ticks !in 0L..2650467743999999999L) return rejectDate()
                // Remaining 172 bytes are Windows timezone metadata. UTC clock
                // reads do not apply that offset or change the host timezone.
                controllerClock=ticks to clockMillis()
                return EpsonFrame(request.fieldA,nodeField,0x65,0,0,byteArrayOf(0x7f,0,0,0))
            }
            if (request.declaredLength != 0 || request.wireBody.size != 4) return rejectDate()
            val (ticks,at)=controllerClock
            val delta=(clockMillis()-at).coerceIn(0,(2650467743999999999L-ticks)/10000)
            val body=java.nio.ByteBuffer.allocate(8).order(java.nio.ByteOrder.LITTLE_ENDIAN).putLong(ticks+delta*10000).array()
            return EpsonFrame(request.fieldA,nodeField,0x81,0,8,body)
        }
        // USB keeps the transport open across RC+ Disconnect/Connect. Its
        // explicit start request needs a fresh greeting on that same stream.
        // This is idempotent and does not reset project, motion or transfer state.
        // Native RC+ sends both zero and nonzero B values (observed: 301). B is
        // opaque peer header metadata, not the channel selector or authentication.
        if (request.opcode == 0x0fL && request.fieldA == 0 && request.fieldB in 0..65535 &&
            request.parameter == 1L && request.declaredLength == 0 &&
            request.wireBody.contentEquals(ByteArray(4))) return greeting()
        if (isSessionDisconnect(request)) return null
        if (request.opcode == 0x83L && request.parameter in setOf(0L, 2L) &&
            request.declaredLength == 0 && request.wireBody.size == 4) {
            // This loopback-only simulator has no configured password and no
            // password-setting service. Report only its own empty setting;
            // never query, import or clear another controller's credentials.
            return EpsonFrame(request.fieldA, nodeField, 0x84, 0, 1, ByteArray(4))
        }
        if (request.parameter == 0L && request.declaredLength == 0 && request.wireBody.size == 4) {
            when (request.opcode) {
                // SpelGetSimulator: Epson's separate desktop simulator service
                // is disabled. Android renders our robot; this is not that service.
                0x11cL -> return EpsonFrame(request.fieldA,nodeField,0x11d,0,0,ByteArray(4))
                // SpelGetCooperativeMode: one independent simulated arm, no
                // multi-robot cooperative motion. Native client decodes parameter.
                0x108L -> return EpsonFrame(request.fieldA,nodeField,0x109,0,0,ByteArray(4))
                // SpelGetBgMainStart: this simulator does not automatically launch
                // background tasks. Native client converts parameter != 0 to true.
                0x113L -> return EpsonFrame(request.fieldA,nodeField,0x114,0,0,ByteArray(4))
                // SpelGetAutoStart: no program is launched automatically.
                0x10bL -> return EpsonFrame(request.fieldA,nodeField,0x10c,0,0,ByteArray(4))
                // Own simulator has no Epson software-option extensions. Count 0
                // is an empty list; never copy keys or claim enabled capabilities.
                0x8fL -> return EpsonFrame(request.fieldA,nodeField,0x90,0,0,ByteArray(4))
                0xabL -> {
                    // SpelGetMacAddress2: first four octets in parameter, last two
                    // in the high word of the minimum body DWORD, both in network order.
                    val octets = identity().macAddress.split('-').map { it.toInt(16) }
                    val prefix = octets.take(4).fold(0L) { value, octet -> (value shl 8) or octet.toLong() }
                    return EpsonFrame(request.fieldA,nodeField,0xac,prefix,0,
                        byteArrayOf(0,0,octets[5].toByte(),octets[4].toByte()))
                }
                0xb1L -> return EpsonFrame(request.fieldA,nodeField,0xb2,0,8,
                    byteArrayOf(0,0,0,0,6,0,0,0)) // installed API's Virtual controller kind
                0xbfL -> return EpsonFrame(request.fieldA,nodeField,0xc0,0,0,ByteArray(4))
                    // Epson Hand service is not implemented; this is separate from the scene gripper.
            }
        }
        if (request.parameter == 0L && request.declaredLength == 0 &&
            request.opcode in listOf(0x73L, 0x78L, 0xfbL)) {
            val current = identity()
            if (request.opcode == 0xfbL) return EpsonFrame(
                request.fieldA, nodeField, 0xfc, current.robotCount.toLong(), 0, ByteArray(4))
            val text = if (request.opcode == 0x73L) current.name else current.serial
            val body = (text + '\u0000').toByteArray(Charsets.US_ASCII)
            return EpsonFrame(request.fieldA, nodeField, request.opcode + 1, 0,
                body.size, body.copyOf(maxOf(4, body.size)))
        }
        if (request.opcode == 0x10L && request.fieldA == 0 &&
            request.declaredLength == 0 && request.wireBody.size == 4) {
            if (request.parameter == 4L) return null
            if (request.parameter == 1L) {
                // Observed timestamp probe; this is not a command acknowledgement.
                val body = request.wireBody.copyOf()
                if (body.all { it == 0.toByte() }) {
                    val tick = clockMillis()
                    for (index in body.indices) body[index] = (tick ushr (8 * index)).toByte()
                }
                return EpsonFrame(0, nodeField, 0x10, 2, 0, body)
            }
        }
        if (request.opcode == 0x70L && request.parameter in setOf(1L, 2L) &&
            request.declaredLength == 0 && request.wireBody.size == 4) {
            val text = if (request.parameter == 1L) version() else EpsonProtocolVersions.MINIMUM_GUI
            require(text.length in 1..64 && text.all { it.code in 32..126 }) { "Invalid simulation version" }
            val body = (text + '\u0000').toByteArray(Charsets.US_ASCII)
            return EpsonFrame(request.fieldA, nodeField, 0x71, 0, body.size, body.copyOf(maxOf(4, body.size)))
        }
        return EpsonFrame(request.fieldA, nodeField, 0x66, 4660, 0, ByteArray(4))
    }

    internal companion object {
        fun isSessionDisconnect(request: EpsonFrame): Boolean =
            request.opcode == 0x0fL && request.fieldA == 0 && request.fieldB in 0..65535 &&
                request.parameter == 4L && request.declaredLength == 0 &&
                request.wireBody.contentEquals(byteArrayOf(1,0,0,0))
    }
}

/** Numeric wire feature level required by RC+ startup. This is not Epson firmware
 * and does not promise the full RC70 command set. Unsupported operations reject;
 * parser-version selector 3 remains unsupported until compiled code is implemented.
 */
object EpsonProtocolVersions {
    const val CONTROLLER_FEATURE_LEVEL = "7.0.0.0"
    const val MINIMUM_GUI = "7.5.3"
}
