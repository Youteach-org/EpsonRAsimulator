package mx.youteachtk.epsonrasimulator.epson.protocol

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import java.io.FilterInputStream
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Secure RFCOMM only. Pairing is managed by Android/Windows system settings. */
@SuppressLint("MissingPermission") // UI requests CONNECT before constructing this listener.
class EpsonBluetoothListener(adapter: BluetoothAdapter) : EpsonStreamListener {
    companion object {
        const val SERVICE_UUID = "6e7b9d30-6b72-4d8a-9f14-0c2a8f5e3101"
    }
    init { check(adapter.isEnabled) { "Activa Bluetooth en los ajustes del sistema" } }
    private val socket = adapter.listenUsingRfcommWithServiceRecord("Epson RA Simulator", UUID.fromString(SERVICE_UUID))
    private val closed = AtomicBoolean(false)
    override val transport = "Bluetooth"
    override val port = 0
    override val isClosed get() = closed.get()
    override fun accept(): EpsonStreamPeer {
        val accepted = socket.accept()
        try { return BluetoothPeer(accepted) }
        catch (error: Exception) { runCatching { accepted.close() }; throw error }
    }
    override fun close() { if (closed.compareAndSet(false, true)) socket.close() }

    private class BluetoothPeer(private val socket: BluetoothSocket) : EpsonStreamPeer {
        private val closed = AtomicBoolean(false)
        @Volatile private var lastReadNanos = System.nanoTime()
        private val watchdog = Executors.newSingleThreadScheduledExecutor { task ->
            Thread(task, "Epson-Bluetooth-idle").apply { isDaemon = true }
        }
        override val description get() = socket.remoteDevice.name ?: socket.remoteDevice.address
        override val input = object : FilterInputStream(socket.inputStream) {
            override fun read(): Int = super.read().also { if (it >= 0) lastReadNanos = System.nanoTime() }
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int =
                `in`.read(bytes, offset, length).also { if (it > 0) lastReadNanos = System.nanoTime() }
        }
        override val output get() = socket.outputStream
        override val isClosed get() = closed.get()
        override fun setReadTimeout(millis: Int) {
            watchdog.scheduleWithFixedDelay({
                if (System.nanoTime() - lastReadNanos >= TimeUnit.MILLISECONDS.toNanos(millis.toLong())) {
                    runCatching { close() }
                }
            }, millis.toLong(), minOf(millis.toLong(), 1000), TimeUnit.MILLISECONDS)
        }
        override fun close() {
            if (closed.compareAndSet(false, true)) {
                watchdog.shutdownNow()
                socket.close()
            }
        }
    }
}
