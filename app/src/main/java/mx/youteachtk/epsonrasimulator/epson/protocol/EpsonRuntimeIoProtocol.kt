package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.RuntimeCommand
import mx.youteachtk.epsonrasimulator.runtime.SharedRuntime
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.io.IoLayout
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.io.IoState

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
    fun packBytes(snapshot: IoState, first: Int, count: Int, input: Boolean) = ByteArray(count) { offset ->
        var value = 0
        for (bit in 0..7) {
            val index = DigitalIoAddress(first + offset * 8 + bit)
            val on = if (input) IoRuntime.input(snapshot, index) else IoRuntime.output(snapshot, index)
            if (on) value = value or (1 shl bit)
        }
        value.toByte()
    }
    fun readBytes(port: Int, count: Int, input: Boolean): ByteArray? {
        val range = if (input) layout.inputRange else layout.outputRange
        val first = port * 8
        val last = (port + count) * 8 - 1
        if (first !in range || last !in range) return null
        return packBytes(runtime.state.ioState, first, count, input)
    }
    fun readSnapshot(): EpsonIoSnapshot? {
        val ranges = listOf(layout.inputRange, layout.outputRange)
        // Native whole-I/O arrays are DWORDs indexed from bit zero. Do not
        // advertise unavailable prefix bits or round a partial DWORD upward.
        if (ranges.any { !it.isEmpty() && (it.first != 0 || (it.last + 1) % 32 != 0) }) return null
        val inputBytes = if (layout.inputRange.isEmpty()) 0 else (layout.inputRange.last + 1) / 8
        val outputBytes = if (layout.outputRange.isEmpty()) 0 else (layout.outputRange.last + 1) / 8
        val snapshot = runtime.state.ioState
        return EpsonIoSnapshot(packBytes(snapshot, 0, inputBytes, true),
            packBytes(snapshot, 0, outputBytes, false))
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
        { address, value -> write(address, value, false) }, ::readBytes, ::readSnapshot)
}
