package com.nsw.companion.home

import android.Manifest
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.SweepGradient
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.nsw.companion.R
import com.nsw.companion.bluetooth.BleConnection
import com.nsw.companion.bluetooth.BleService
import com.nsw.companion.ui.Orbit
import com.nsw.companion.ui.card
import com.nsw.companion.ui.dot
import com.nsw.companion.ui.dp
import com.nsw.companion.ui.filledButton
import com.nsw.companion.ui.horizontal
import com.nsw.companion.ui.iconButton
import com.nsw.companion.ui.label
import com.nsw.companion.ui.padForSystemBars
import com.nsw.companion.ui.rounded
import com.nsw.companion.ui.share
import com.nsw.companion.ui.stack
import com.nsw.companion.ui.title
import com.nsw.companion.ui.vertical

/** Bluetooth permissions granted and Bluetooth on; otherwise asks or [say]s why, and returns false. */
internal fun Activity.btReady(say: (String) -> Unit): Boolean {
    // Notification permission is optional: without it the service still runs, the notification is just hidden.
    val bt = arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    if (bt.any { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }) {
        requestPermissions(bt, 1)
        return false
    }
    if (!getSystemService(BluetoothManager::class.java).adapter.isEnabled) {
        say("Turn on phone Bluetooth first.")
        return false
    }
    return true
}

/** Scan for the watch and pair with it. Returns RESULT_OK once a watch is saved; the home screen then connects. */
@SuppressLint("MissingPermission") // every Bluetooth call is behind btReady()
class PairActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private val adapter by lazy { getSystemService(BluetoothManager::class.java).adapter }

    private lateinit var radar: Radar
    private lateinit var stateDot: View
    private lateinit var infoView: TextView
    private lateinit var results: LinearLayout
    private lateinit var scanButton: View

    private var scanning = false
    private val found = mutableSetOf<String>()
    private var pairingAddress: String? = null
    private var pairingName = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        radar = Radar(this)
        stateDot = dot(8)
        infoView = label(sizeSp = 14f).apply { setTextColor(0xFFCFD5DF.toInt()) }
        results = vertical()
        scanButton = filledButton("Scan again") { startScan() }

        val column = vertical().apply {
            addView(iconButton(R.drawable.ic_close, "Close") { finish() }, LinearLayout.LayoutParams(dp(44), dp(44)))
            stack(title("Pair your watch"), 18)
            stack(label("Keep the watch close, with Bluetooth on and not linked to another phone.", dim = true), 8)
            addView(radar, LinearLayout.LayoutParams(dp(240), dp(240)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(22)
            })
            stack(horizontal().apply {
                gravity = Gravity.CENTER
                addView(stateDot)
                addView(infoView)
            }, 16)
            stack(results, 6)
            stack(scanButton, 18)
            stack(label("Next: enter the passkey shown on the watch.", 13f, dim = true).apply {
                gravity = Gravity.CENTER
            }, 18)
        }
        val root = ScrollView(this).apply { addView(column) }
        root.padForSystemBars(extraDp = 20)
        setContentView(root)

        registerReceiver(bondReceiver, IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED), RECEIVER_NOT_EXPORTED)
    }

    override fun onStart() {
        super.onStart()
        if (pairingAddress == null) startScan()
    }

    override fun onStop() {
        stopScan()
        super.onStop()
    }

    override fun onDestroy() {
        unregisterReceiver(bondReceiver)
        super.onDestroy()
    }

    private fun say(text: String, live: Boolean = false) {
        infoView.text = text
        (stateDot.background as GradientDrawable).setColor(if (live) Orbit.ACCENT else Orbit.MUTED)
        radar.sweeping = scanning
        scanButton.visibility = if (scanning || pairingAddress != null) View.GONE else View.VISIBLE
    }

    // ---- scan & pair -------------------------------------------------------

    private fun startScan() {
        if (!btReady(::say)) return
        stopScan()
        found.clear()
        results.removeAllViews()
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(BleConnection.SERVICE_UUID)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        adapter.bluetoothLeScanner.startScan(listOf(filter), settings, scanCallback)
        scanning = true
        say("Scanning for the watch...", live = true)
        handler.postDelayed(::onScanTimeout, 10_000)
    }

    private fun onScanTimeout() {
        stopScan()
        say(if (found.isEmpty()) "No watch found. Is its Bluetooth on and not connected elsewhere?"
            else "Tap your watch to pair.")
    }

    private fun stopScan() {
        handler.removeCallbacksAndMessages(null)
        if (!scanning) return
        scanning = false
        radar.sweeping = false
        if (adapter.isEnabled) adapter.bluetoothLeScanner?.stopScan(scanCallback)
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device
            if (!found.add(device.address)) return
            val name = result.scanRecord?.deviceName ?: device.name ?: "Unknown"
            results.stack(deviceRow(name, device.address, result.rssi) { pick(device, name) }, 10)
        }

        override fun onScanFailed(errorCode: Int) {
            scanning = false
            say("Scan failed (error $errorCode)")
        }
    }

    private fun deviceRow(name: String, address: String, rssi: Int, onClick: () -> Unit) = horizontal().apply {
        card(clickable = true)
        val icon = ImageView(context).apply {
            setImageResource(R.drawable.ic_watch)
            imageTintList = ColorStateList.valueOf(Orbit.ACCENT)
            background = context.rounded(Orbit.tint(Orbit.ACCENT, 0x26), 12)
            scaleType = ImageView.ScaleType.CENTER
        }
        addView(icon, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) })
        val signal = when {
            rssi >= -60 -> "Strong signal"
            rssi >= -80 -> "Good signal"
            else -> "Weak signal"
        }
        share(vertical().apply {
            addView(label(name, 15f, bold = true))
            addView(label("$signal · $address", 12f, dim = true))
        })
        setOnClickListener { onClick() }
    }

    private fun pick(device: BluetoothDevice, name: String) {
        stopScan()
        results.removeAllViews()
        if (device.bondState == BluetoothDevice.BOND_BONDED) return saved(device.address, name)
        pairingAddress = device.address
        pairingName = name
        say("Pairing... enter the passkey shown on the watch.", live = true)
        if (!device.createBond()) {
            pairingAddress = null
            say("Pairing could not start, try again.")
        }
    }

    private val bondReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val device = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION") intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
            }
            val address = pairingAddress ?: return
            if (device?.address != address) return
            when (intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1)) {
                BluetoothDevice.BOND_BONDED -> {
                    pairingAddress = null
                    saved(address, pairingName)
                }
                BluetoothDevice.BOND_NONE -> {
                    pairingAddress = null
                    say("Pairing failed or cancelled.")
                }
            }
        }
    }

    private fun saved(address: String, name: String) {
        BleService.save(this, address, name)
        setResult(RESULT_OK)
        finish()
    }
}

/** Rings with a sweep that turns while scanning; still when animations are off in system settings. */
private class Radar(ctx: Context) : View(ctx) {
    var sweeping = false
        set(v) { field = v; invalidate() }

    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * ctx.dp(1) }
    private val sweep = Paint(Paint.ANTI_ALIAS_FLAG)
    private val center = Paint(Paint.ANTI_ALIAS_FLAG)
    private val icon = ctx.getDrawable(R.drawable.ic_watch)!!.mutate().apply { setTint(Orbit.ACCENT) }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(cx, cy) - ring.strokeWidth
        ring.color = 0xFF14171D.toInt()
        c.drawLine(cx - r, cy, cx + r, cy, ring)
        c.drawLine(cx, cy - r, cx, cy + r, ring)
        for ((f, color) in listOf(1f to Orbit.LINE_DIM, 0.74f to Orbit.LINE_DIM, 0.48f to Orbit.LINE)) {
            ring.color = color
            c.drawCircle(cx, cy, r * f, ring)
        }

        if (sweeping) {
            val moving = ValueAnimator.areAnimatorsEnabled()
            val angle = if (moving) (SystemClock.uptimeMillis() % 3000) / 3000f * 360f else 0f
            sweep.shader = SweepGradient(cx, cy, intArrayOf(0, 0, Orbit.tint(Orbit.ACCENT, 0x59)), floatArrayOf(0f, 0.83f, 1f))
            c.save()
            c.rotate(angle, cx, cy)
            c.drawCircle(cx, cy, r, sweep)
            c.restore()
            if (moving) postInvalidateOnAnimation()
        }

        val half = context.dp(24).toFloat()
        center.style = Paint.Style.FILL
        center.color = Orbit.SURFACE
        c.drawRoundRect(cx - half, cy - half, cx + half, cy + half, half * 0.66f, half * 0.66f, center)
        center.style = Paint.Style.STROKE
        center.strokeWidth = context.dp(1).toFloat()
        center.color = Orbit.ACCENT
        c.drawRoundRect(cx - half, cy - half, cx + half, cy + half, half * 0.66f, half * 0.66f, center)
        val i = context.dp(11)
        icon.setBounds((cx - i).toInt(), (cy - i).toInt(), (cx + i).toInt(), (cy + i).toInt())
        icon.draw(c)
    }
}
