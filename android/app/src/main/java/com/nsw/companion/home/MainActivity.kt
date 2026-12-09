package com.nsw.companion.home

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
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
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.nsw.companion.alarm.AlarmsActivity
import com.nsw.companion.battery.BatteryActivity
import com.nsw.companion.bluetooth.BleConnection
import com.nsw.companion.bluetooth.BleService
import com.nsw.companion.bluetooth.BleState
import com.nsw.companion.log.LogActivity
import com.nsw.companion.log.LogStore
import com.nsw.companion.notify.AppsActivity
import com.nsw.companion.notify.DebugActivity
import com.nsw.companion.ui.card
import com.nsw.companion.ui.dot
import com.nsw.companion.ui.filledButton
import com.nsw.companion.ui.horizontal
import com.nsw.companion.ui.label
import com.nsw.companion.ui.padForSystemBars
import com.nsw.companion.ui.share
import com.nsw.companion.ui.stack
import com.nsw.companion.ui.textButton
import com.nsw.companion.ui.vertical
import com.nsw.companion.wifi.wifiError
import com.nsw.companion.wifi.wifiJson

/** Pick and pair the watch, start/stop the background connection, show its status. */
@SuppressLint("MissingPermission") // every Bluetooth call is behind hasBluetoothPermission()
class MainActivity : Activity() {

    private val permissions = buildList {
        add(Manifest.permission.BLUETOOTH_SCAN)
        add(Manifest.permission.BLUETOOTH_CONNECT)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        // Calls, optional: state (+ number, + caller name), and accept/decline from the watch.
        add(Manifest.permission.READ_PHONE_STATE)
        add(Manifest.permission.READ_CALL_LOG)
        add(Manifest.permission.READ_CONTACTS)
        add(Manifest.permission.ANSWER_PHONE_CALLS)
        // Weather, optional: city-level location is enough.
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
    }.toTypedArray()

    private val handler = Handler(Looper.getMainLooper())
    private val adapter by lazy { getSystemService(BluetoothManager::class.java).adapter }

    private lateinit var stateDot: View
    private lateinit var stateView: TextView
    private lateinit var detailView: TextView
    private lateinit var watchView: TextView
    private lateinit var infoView: TextView
    private lateinit var results: LinearLayout
    private lateinit var accessView: TextView

    private var scanning = false
    private val found = mutableSetOf<String>()
    private var pairingAddress: String? = null
    private var pairingName = ""

    private val statusListener: (BleState, String) -> Unit = { state, text -> showStatus(state, text) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LogStore.init(this)

        stateDot = dot(12)
        stateView = label(sizeSp = 22f, bold = true)
        detailView = label(dim = true)
        watchView = label(dim = true)
        infoView = label("Tap Scan to find your watch.", dim = true)
        results = vertical()

        val header = horizontal().apply {
            share(label("NSW Companion", 26f, bold = true))
            addView(textButton("Logs") { startActivity(Intent(this@MainActivity, LogActivity::class.java)) })
        }

        val statusCard = vertical().apply {
            card()
            addView(horizontal().apply { addView(stateDot); addView(stateView) })
            stack(detailView, 4)
            stack(watchView, 12)
        }

        val actions = horizontal().apply {
            share(filledButton("Connect") { connect() })
            share(textButton("Disconnect") { BleService.disconnect(this@MainActivity) })
            share(textButton("Forget") { forget() })
        }

        accessView = label(dim = true)
        val notifyCard = vertical().apply {
            card()
            addView(label("Notifications", 17f, bold = true))
            stack(accessView, 4)
            stack(horizontal().apply {
                share(textButton("Apps") { startActivity(Intent(this@MainActivity, AppsActivity::class.java)) })
                share(textButton("Access") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) })
                share(textButton("Debug") { startActivity(Intent(this@MainActivity, DebugActivity::class.java)) })
            }, 8)
        }

        val alarmCard = horizontal().apply {
            card()
            share(label("Alarms", 17f, bold = true))
            addView(textButton("Open") { startActivity(Intent(this@MainActivity, AlarmsActivity::class.java)) })
        }

        val batteryCard = horizontal().apply {
            card()
            share(label("Watch battery", 17f, bold = true))
            addView(textButton("Open") { startActivity(Intent(this@MainActivity, BatteryActivity::class.java)) })
        }

        val ssidInput = EditText(this).apply { hint = "Network name (SSID)"; isSingleLine = true }
        val passInput = EditText(this).apply {
            hint = "Password"
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val wifiCard = vertical().apply {
            card()
            addView(label("Watch Wi-Fi", 17f, bold = true))
            stack(ssidInput, 4)
            stack(passInput)
            stack(filledButton("Save") { saveWifi(ssidInput, passInput) }, 8)
        }

        val pairCard = vertical().apply {
            card()
            addView(horizontal().apply {
                share(label("Pair a watch", 17f, bold = true))
                addView(filledButton("Scan") { startScan() })
            })
            stack(infoView, 4)
            stack(results, 8)
        }

        val column = vertical().apply {
            stack(header)
            stack(statusCard, 16)
            stack(actions, 8)
            stack(notifyCard, 24)
            stack(alarmCard, 24)
            stack(batteryCard, 24)
            stack(wifiCard, 24)
            stack(pairCard, 24)
        }
        val root = ScrollView(this).apply { addView(column) }
        root.padForSystemBars(extraDp = 20)
        setContentView(root)

        val bondFilter = IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(bondReceiver, bondFilter, RECEIVER_NOT_EXPORTED)
        else registerReceiver(bondReceiver, bondFilter)

        if (permissions.any { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }) requestPermissions(permissions, 1)
    }

    override fun onStart() {
        super.onStart()
        BleService.statusListeners += statusListener
        showStatus(BleService.state, BleService.status)
        refreshWatch()
        val granted = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(packageName) == true
        accessView.text = if (granted) "Notification access: granted"
                          else "Notification access: not granted. Tap Access and allow NSW Companion."
    }

    override fun onStop() {
        BleService.statusListeners -= statusListener
        stopScan()
        super.onStop()
    }

    override fun onDestroy() {
        unregisterReceiver(bondReceiver)
        super.onDestroy()
    }

    private fun showStatus(state: BleState, text: String) {
        val (title, color) = when (state) {
            BleState.CONNECTED -> "Connected" to 0xFF2E7D32.toInt()
            BleState.CONNECTING -> "Connecting" to 0xFFF9A825.toInt()
            BleState.FAILED -> "Failed" to 0xFFC62828.toInt()
            BleState.OFF -> "Not connected" to 0xFF9E9E9E.toInt()
        }
        stateView.text = title
        (stateDot.background as GradientDrawable).setColor(color)
        detailView.text = text
        detailView.visibility = if (text == title) View.GONE else View.VISIBLE
    }

    // ---- scan & pair -------------------------------------------------------

    private fun startScan() {
        if (!ready()) return
        stopScan()
        found.clear()
        results.removeAllViews()
        infoView.text = "Scanning for the watch (10 s)..."
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(BleConnection.SERVICE_UUID)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        adapter.bluetoothLeScanner.startScan(listOf(filter), settings, scanCallback)
        scanning = true
        handler.postDelayed(::onScanTimeout, 10_000)
    }

    private fun onScanTimeout() {
        stopScan()
        infoView.text = if (found.isEmpty()) "No watch found. Is its Bluetooth on and not connected elsewhere?"
                        else "Tap your watch to pair."
    }

    private fun stopScan() {
        handler.removeCallbacksAndMessages(null)
        if (!scanning) return
        scanning = false
        if (adapter.isEnabled) adapter.bluetoothLeScanner?.stopScan(scanCallback)
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device
            if (!found.add(device.address)) return
            val name = result.scanRecord?.deviceName ?: device.name ?: "Unknown"
            results.stack(deviceRow(name, device.address) { pick(device, name) }, 8)
        }

        override fun onScanFailed(errorCode: Int) {
            scanning = false
            infoView.text = "Scan failed (error $errorCode)"
        }
    }

    private fun deviceRow(name: String, address: String, onClick: () -> Unit) = vertical().apply {
        card(clickable = true)
        addView(label(name, 16f, bold = true))
        addView(label(address, 13f, dim = true))
        setOnClickListener { onClick() }
    }

    private fun pick(device: BluetoothDevice, name: String) {
        stopScan()
        results.removeAllViews()
        if (device.bondState == BluetoothDevice.BOND_BONDED) return saveAndConnect(device.address, name)
        pairingAddress = device.address
        pairingName = name
        infoView.text = "Pairing... enter the passkey shown on the watch."
        if (!device.createBond()) {
            pairingAddress = null
            infoView.text = "Pairing could not start, try again."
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
                    saveAndConnect(address, pairingName)
                }
                BluetoothDevice.BOND_NONE -> {
                    pairingAddress = null
                    infoView.text = "Pairing failed or cancelled."
                }
            }
        }
    }

    // ---- connection --------------------------------------------------------

    private fun saveAndConnect(address: String, name: String) {
        BleService.save(this, address, name)
        refreshWatch()
        infoView.text = "Paired."
        connect()
    }

    private fun connect() {
        if (!ready()) return
        if (BleService.savedAddress(this) == null) {
            infoView.text = "Scan and pick the watch first."
            return
        }
        askBatteryExemption()
        BleService.connect(this)
    }

    private fun forget() {
        BleService.forget(this)
        refreshWatch()
        infoView.text = "Forgotten. To pair again from scratch, also remove NSW in the phone's Bluetooth settings."
    }

    /** Without this, Doze can cut the connection while the phone sits idle. */
    private fun askBatteryExemption() {
        if (getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)) return
        startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
        )
    }

    // ---- watch wi-fi -------------------------------------------------------

    /** Not kept on the phone: the watch stores it. */
    private fun saveWifi(ssidInput: EditText, passInput: EditText) {
        val ssid = ssidInput.text.toString()
        val pass = passInput.text.toString()
        wifiError(ssid, pass)?.let { return toast(it) }
        AlertDialog.Builder(this)
            .setTitle("Save Wi-Fi?")
            .setMessage("This will save and restart the watch")
            .setPositiveButton("Save") { _, _ ->
                if (BleService.state != BleState.CONNECTED) return@setPositiveButton toast("Watch not connected.")
                val err = BleService.send(wifiJson(ssid, pass), logAs = wifiJson(ssid, "***"))
                if (err != null) return@setPositiveButton toast("Not sent: $err")
                passInput.text.clear()
                toast("Sent. The watch is restarting.")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    // ---- helpers -----------------------------------------------------------

    private fun ready(): Boolean {
        if (!hasBluetoothPermission()) {
            requestPermissions(permissions, 1)
            return false
        }
        if (!adapter.isEnabled) {
            infoView.text = "Turn on phone Bluetooth first."
            return false
        }
        return true
    }

    // Notification permission is optional: without it the service still runs, the notification is just hidden.
    private fun hasBluetoothPermission() = listOf(
        Manifest.permission.BLUETOOTH_SCAN,
        Manifest.permission.BLUETOOTH_CONNECT,
    ).all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private fun refreshWatch() {
        val address = BleService.savedAddress(this)
        watchView.text = if (address == null) "No watch saved"
                         else "${BleService.savedName(this)}  ·  $address"
    }
}
