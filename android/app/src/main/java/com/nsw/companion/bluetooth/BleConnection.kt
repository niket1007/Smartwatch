package com.nsw.companion.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.nsw.companion.log.LogStore
import java.util.UUID
import kotlin.math.min

/** What the status dot shows; the status text carries the detail (attempt number, reason). */
enum class BleState { OFF, CONNECTING, CONNECTED, FAILED }

/**
 * One GATT link to the watch, with the retry rule:
 * an attempt = connect -> discover services -> enable notifications -> request MTU.
 * Any step failing, or the whole attempt taking longer than 15 s, counts as one failed attempt.
 * Up to 10 attempts with backoff 2 s, 4 s, 8 s ... capped at 30 s, then "Failed".
 * The counter resets after every successful connection, so a later drop gets 10 fresh attempts.
 *
 * Everything runs on the main thread: GATT callbacks arrive on a binder thread and are posted here.
 */
@SuppressLint("MissingPermission") // BLUETOOTH_CONNECT is checked by MainActivity / startForeground before we get here
class BleConnection(
    private val context: Context,
    private val onStatus: (BleState, String) -> Unit,
    /** One full line from the watch, without the newline. Main thread. */
    private val onLine: (String) -> Unit,
) {
    companion object {
        // Nordic UART service, as advertised by the watch firmware (src/Bluetooth/bluetooth_manager.h).
        val SERVICE_UUID: UUID = UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E")
        /** Watch -> phone (NOTIFY). */
        val WATCH_TX_UUID: UUID = UUID.fromString("6E400003-B5A3-F393-E0A9-E50E24DCCA9E")
        /** Phone -> watch (WRITE). */
        val WATCH_RX_UUID: UUID = UUID.fromString("6E400002-B5A3-F393-E0A9-E50E24DCCA9E")
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        const val MAX_ATTEMPTS = 10
        private const val ATTEMPT_TIMEOUT_MS = 15_000L
        private const val MAX_BACKOFF_MS = 30_000L
        private const val MTU = 131 // same request size Gadgetbridge uses for Bangle.js
    }

    private val handler = Handler(Looper.getMainLooper())
    private val adapter = context.getSystemService(BluetoothManager::class.java).adapter
    private var gatt: BluetoothGatt? = null
    private var address: String? = null
    private var attempt = 0
    private var connected = false
    private var rx: BluetoothGattCharacteristic? = null
    private var mtu = 23
    private val outQueue = ArrayDeque<ByteArray>()
    private var writing = false
    private val lines = LineBuffer()

    private val attemptTimeout = Runnable { fail("no response in ${ATTEMPT_TIMEOUT_MS / 1000}s") }
    private val nextAttempt = Runnable { connectNext() }

    /** Start (or restart) connecting with a fresh set of 10 attempts. */
    fun start(address: String) {
        this.address = address
        attempt = 0
        reset()
        connectNext()
    }

    fun stop() {
        address = null
        reset()
        onStatus(BleState.OFF, "Disconnected")
    }

    /** Phone Bluetooth switched off: drop the link, don't burn attempts. */
    fun onBluetoothOff() {
        if (address == null) return
        reset()
        onStatus(BleState.OFF, "Phone Bluetooth off")
    }

    fun onBluetoothOn() {
        start(address ?: return)
    }

    private fun reset() {
        handler.removeCallbacks(attemptTimeout)
        handler.removeCallbacks(nextAttempt)
        connected = false
        rx = null
        mtu = 23
        outQueue.clear()
        writing = false
        lines.clear()
        gatt?.let {
            it.disconnect()
            it.close() // close() every time, or Android leaks GATT clients and starts failing with status 133
        }
        gatt = null
    }

    private fun connectNext() {
        val target = address ?: return
        if (!adapter.isEnabled) {
            onStatus(BleState.OFF, "Phone Bluetooth off")
            return
        }
        attempt++
        onStatus(BleState.CONNECTING, "Connecting (attempt $attempt/$MAX_ATTEMPTS)")
        LogStore.phone("Connect request to $target (attempt $attempt)")
        handler.postDelayed(attemptTimeout, ATTEMPT_TIMEOUT_MS)
        gatt = adapter.getRemoteDevice(target)
            .connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
    }

    private fun fail(reason: String) {
        val wasConnected = connected
        reset()
        if (wasConnected) attempt = 0
        if (attempt >= MAX_ATTEMPTS) {
            onStatus(BleState.FAILED, "Failed after $MAX_ATTEMPTS attempts ($reason)")
            return
        }
        val delay = min(1_000L shl attempt, MAX_BACKOFF_MS) // 2s, 4s, 8s, 16s, 30s...; 1s right after a drop
        val prefix = if (wasConnected) "Connection lost" else "Attempt $attempt/$MAX_ATTEMPTS failed"
        onStatus(BleState.CONNECTING, "$prefix: $reason. Retrying in ${delay / 1000}s")
        handler.postDelayed(nextAttempt, delay)
    }

    private fun onReady() {
        handler.removeCallbacks(attemptTimeout)
        connected = true
        attempt = 0
        onStatus(BleState.CONNECTED, "Connected")
    }

    /** Run on the main thread, and only if [g] is still the current link (late callbacks from closed links are ignored). */
    private fun onMain(g: BluetoothGatt, block: () -> Unit) {
        handler.post { if (g === gatt) block() }
    }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) = onMain(g) {
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                LogStore.watch("Link up")
                LogStore.phone("Discover services")
                if (!g.discoverServices()) fail("service discovery did not start")
            } else {
                LogStore.watch("Link down (status $status)")
                fail("disconnected, status $status")
            }
        }

        @Suppress("DEPRECATION") // pre-33 descriptor write API is the only one on Android 12
        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) = onMain(g) {
            if (status != BluetoothGatt.GATT_SUCCESS) return@onMain fail("service discovery status $status")
            val ch = g.getService(SERVICE_UUID)?.getCharacteristic(WATCH_TX_UUID)
                ?: return@onMain fail("watch UART service not found")
            val cccd = ch.getDescriptor(CCCD_UUID) ?: return@onMain fail("notify descriptor missing")
            rx = g.getService(SERVICE_UUID)?.getCharacteristic(WATCH_RX_UUID) // not fatal: send() reports it
            LogStore.watch("Services discovered")

            g.setCharacteristicNotification(ch, true)
            LogStore.phone("Enable notifications (CCCD = 01 00)")
            val value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            val started = if (Build.VERSION.SDK_INT >= 33) {
                g.writeDescriptor(cccd, value) == BluetoothStatusCodes.SUCCESS
            } else {
                cccd.value = value
                g.writeDescriptor(cccd)
            }
            if (!started) fail("enable notifications was rejected")
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) = onMain(g) {
            if (status != BluetoothGatt.GATT_SUCCESS) return@onMain fail("enable notifications status $status")
            LogStore.watch("Notifications enabled")
            LogStore.phone("Request MTU $MTU")
            if (!g.requestMtu(MTU)) fail("MTU request did not start")
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) = onMain(g) {
            // A refused MTU is not fatal: the link still works with the default 23-byte MTU.
            LogStore.watch("MTU = $mtu (status $status)")
            if (status == BluetoothGatt.GATT_SUCCESS) this@BleConnection.mtu = mtu
            onReady()
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, ch: BluetoothGattCharacteristic, status: Int) = onMain(g) {
            writing = false
            if (status == BluetoothGatt.GATT_SUCCESS) pump() else {
                outQueue.clear()
                LogStore.phone("Write failed (status $status)")
            }
        }

        // Android 13+ delivers data here.
        override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray) {
            received(g, value.copyOf())
        }

        // Android 12 delivers data here (and 13+ may forward to it too, hence the SDK check).
        @Deprecated("Deprecated in Java")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33) received(g, ch.value.copyOf())
        }
    }

    /**
     * Send one JSON line to the watch: text + "\n", cut into MTU-sized writes sent one after another.
     * Returns null when queued, or the reason it was not sent. Main thread only.
     */
    fun send(text: String): String? {
        if (!connected) return "Not connected"
        if (rx == null) return "Watch has no UART write characteristic"
        val bytes = (text + "\n").toByteArray(Charsets.UTF_8)
        val chunk = mtu - 3
        for (i in bytes.indices step chunk) outQueue.addLast(bytes.copyOfRange(i, min(i + chunk, bytes.size)))
        pump()
        return null
    }

    @Suppress("DEPRECATION") // pre-33 write API is the only one on Android 12
    private fun pump() {
        if (writing) return
        val g = gatt ?: return
        val ch = rx ?: return
        val part = outQueue.removeFirstOrNull() ?: return
        val type = if (ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE != 0)
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT else BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        val started = if (Build.VERSION.SDK_INT >= 33) {
            g.writeCharacteristic(ch, part, type) == BluetoothStatusCodes.SUCCESS
        } else {
            ch.writeType = type
            ch.value = part
            g.writeCharacteristic(ch)
        }
        if (started) writing = true else {
            outQueue.clear()
            LogStore.phone("Write could not start")
        }
    }

    // The log shows raw chunks; complete lines go to onLine.
    private fun received(g: BluetoothGatt, bytes: ByteArray) = onMain(g) {
        LogStore.watch(String(bytes, Charsets.UTF_8).trimEnd())
        lines.feed(bytes).forEach(onLine)
    }
}

/** Joins MTU-sized chunks into newline-terminated lines. Bytes, not chars, so a UTF-8 char split across chunks survives. */
class LineBuffer {
    private val buf = java.io.ByteArrayOutputStream()

    fun feed(bytes: ByteArray): List<String> {
        val out = mutableListOf<String>()
        for (b in bytes) {
            if (b == '\n'.code.toByte()) {
                out += String(buf.toByteArray(), Charsets.UTF_8).trimEnd('\r')
                buf.reset()
            } else {
                if (buf.size() >= 4096) buf.reset() // a watch that never sends a newline must not grow this forever
                buf.write(b.toInt())
            }
        }
        return out
    }

    fun clear() = buf.reset()
}
