package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.RuntimeCommand
import mx.youteachtk.epsonrasimulator.runtime.SharedRuntime
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.io.IoLayout
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime

/** Adapter onto the same state used by SPEL source actions and the scene.
 * The default matches the existing source subset; it is not a physical I/O count.
 */
fun runtimeIoProtocol(
    nodeField: Int,
    runtime: SharedRuntime,
    layout: IoLayout = IoLayout(0..4095, 0..4095)
): EpsonIoProtocol {
    require(layout.inputRange.isEmpty() || layout.inputRange.last <= 4095)
    require(layout.outputRange.isEmpty() || layout.outputRange.last <= 4095)
    fun read(address: Int, input: Boolean): Boolean? {
        if (address !in if (input) layout.inputRange else layout.outputRange) return null
        val index = DigitalIoAddress(address)
        return if (input) IoRuntime.input(runtime.state.ioState, index)
            else IoRuntime.output(runtime.state.ioState, index)
    }
    fun readBytes(port: Int, count: Int, input: Boolean): ByteArray? {
        val range = if (input) layout.inputRange else layout.outputRange
        val first = port * 8
        val last = (port + count) * 8 - 1
        if (first !in range || last !in range) return null
        val snapshot = runtime.state.ioState
        return ByteArray(count) { offset ->
            var value = 0
            for (bit in 0..7) {
                val index = DigitalIoAddress(first + offset * 8 + bit)
                val on = if (input) IoRuntime.input(snapshot, index) else IoRuntime.output(snapshot, index)
                if (on) value = value or (1 shl bit)
            }
            value.toByte()
        }
    }
    fun write(address: Int, value: Boolean, input: Boolean): Boolean {
        if (read(address, input) == null) return false
        val activeTool = runtime.state.toolState.activeToolId
        val gripperOutput = activeTool?.let { runtime.state.toolState.definitions[it]?.gripper?.closeOutput }
        val actuatesGripper = !input && gripperOutput?.value == address
        if (actuatesGripper && runtime.state.collisionStop != null) return false
        return try {
            val index = DigitalIoAddress(address)
            runtime.dispatch(if (input) RuntimeCommand.SetDigitalInput(index, value)
                else RuntimeCommand.SetDigitalOutput(index, value))
            val applied = read(address, input) == value
            // Like the existing gripper UI, an accepted manual output change
            // starts its animation. Other I/O never wakes the simulation clock.
            if (applied && actuatesGripper) runtime.dispatch(RuntimeCommand.StartClock)
            applied
        } catch (_: IllegalArgumentException) {
            false // Sensor-owned input, motion-owned gripper, or invalid address.
        } catch (_: IllegalStateException) {
            false // Runtime rejected this state transition.
        }
    }
    return EpsonIoProtocol(nodeField, { read(it, true) }, { read(it, false) },
        { address, value -> write(address, value, true) },
        { address, value -> write(address, value, false) }, ::readBytes)
}
