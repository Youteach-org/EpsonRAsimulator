package mx.youteachtk.epsonrasimulator.runtime.task

/** Native point definition state. Undefined backing values must never supply a coordinate. */
object TaskPointDefinition {
    const val ALL_UNDEFINED = 262143
    const val SIX_AXIS = 448
    const val COORDINATES = 63
    const val POSITION = 7
    const val HAND = 512
    const val ELBOW = 1024
    const val WRIST = 2048
    const val J6 = 4096
    const val J4 = 8192

    fun configurationBits(flags: TaskPointConfiguration): Int =
        (if (flags.hand != null) HAND else 0) or (if (flags.elbow != null) ELBOW else 0) or
            (if (flags.wrist != null) WRIST else 0) or (if (flags.j6 != null) J6 else 0) or
            (if (flags.j4 != null) J4 else 0)

    fun coordinateBit(axis: Int): Int {
        require(axis in 0..5)
        return 1 shl axis
    }

    fun coordinateDefined(mask: Int, axis: Int): Boolean = mask and coordinateBit(axis) == 0
    fun coordinatesDefined(mask: Int): Boolean = mask and COORDINATES == 0
    fun requireCoordinates(mask: Int) = require(coordinatesDefined(mask)) { "Point coordinates are undefined" }
}
