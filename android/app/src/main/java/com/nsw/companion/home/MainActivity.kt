package com.nsw.companion.home

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import com.nsw.companion.R
import com.nsw.companion.alarm.Alarms
import com.nsw.companion.alarm.AlarmsActivity
import com.nsw.companion.alarm.nextAlarm
import com.nsw.companion.battery.Battery
import com.nsw.companion.battery.BatteryActivity
import com.nsw.companion.battery.drainPerDay
import com.nsw.companion.bluetooth.BleService
import com.nsw.companion.bluetooth.BleState
import com.nsw.companion.log.LogActivity
import com.nsw.companion.log.LogStore
import com.nsw.companion.notify.AppsActivity
import com.nsw.companion.notify.DebugActivity
import com.nsw.companion.ui.MEDIUM
import com.nsw.companion.ui.Orbit
import com.nsw.companion.ui.boxed
import com.nsw.companion.ui.card
import com.nsw.companion.ui.dot
import com.nsw.companion.ui.dp
import com.nsw.companion.ui.filledButton
import com.nsw.companion.ui.horizontal
import com.nsw.companion.ui.iconButton
import com.nsw.companion.ui.label
import com.nsw.companion.ui.rounded
import com.nsw.companion.ui.share
import com.nsw.companion.ui.stack
import com.nsw.companion.ui.tabScreen
import com.nsw.companion.ui.textButton
import com.nsw.companion.ui.toast
import com.nsw.companion.ui.vertical
import com.nsw.companion.wifi.gmtLabel
import com.nsw.companion.wifi.localGmtOffsetSec
import com.nsw.companion.wifi.wifiError
import com.nsw.companion.wifi.wifiJson
import kotlin.math.roundToInt

/** The watch at a glance: link + battery ring, connect / forget, and tiles into each feature. Pairing is PairActivity. */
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

    private lateinit var ring: StatusRing
    private lateinit var nameView: TextView
    private lateinit var pill: LinearLayout
    private lateinit var pillDot: View
    private lateinit var pillText: TextView
    private lateinit var detailView: TextView
    private lateinit var connectButton: TextView
    private lateinit var forgetButton: View
    private lateinit var pairButton: View
    private lateinit var notifySub: TextView
    private lateinit var alarmSub: TextView
    private lateinit var batterySub: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LogStore.init(this)
        Battery.init(this)

        val logo = View(this).apply { background = rounded(0, 9, Orbit.ACCENT) }
        val menu = iconButton(R.drawable.ic_menu, "More") { showMenu(it) }
        val header = horizontal().apply {
            addView(logo, LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(10) })
            share(label("NSW Companion", 18f, bold = true))
            addView(menu, LinearLayout.LayoutParams(dp(44), dp(44)))
        }

        ring = StatusRing(this)
        nameView = label(sizeSp = 22f, bold = true).apply { gravity = Gravity.CENTER }
        pillDot = dot(8)
        pillText = label(sizeSp = 13f, bold = true)
        pill = horizontal().apply {
            setPadding(dp(12), dp(6), dp(12), dp(6))
            addView(pillDot)
            addView(pillText)
        }
        detailView = label(sizeSp = 13f, dim = true).apply { gravity = Gravity.CENTER }

        connectButton = textButton("") { if (BleService.state == BleState.OFF || BleService.state == BleState.FAILED) connect() else BleService.disconnect(this) }
        forgetButton = textButton("Forget watch") { forget() }
        pairButton = filledButton("Pair a watch") { startActivityForResult(Intent(this, PairActivity::class.java), PAIR) }
        val actions = horizontal().apply {
            share(connectButton)
            share(forgetButton, 10)
            share(pairButton)
        }

        notifySub = sub()
        alarmSub = sub()
        batterySub = sub()
        val tiles = vertical().apply {
            addView(horizontal().apply {
                share(tile(R.drawable.ic_bell, "Notifications", notifySub) { open(AppsActivity::class.java) })
                share(tile(R.drawable.ic_alarm, "Alarms", alarmSub) { open(AlarmsActivity::class.java) }, 12)
            })
            stack(horizontal().apply {
                share(tile(R.drawable.ic_chart, "Battery history", batterySub) { open(BatteryActivity::class.java) })
                share(tile(R.drawable.ic_wifi, "Watch Wi‑Fi", sub().apply { text = "Send a network" }) { wifiDialog("", "") }, 12)
            }, 12)
        }

        val content = vertical().apply {
            addView(header)
            addView(ring, LinearLayout.LayoutParams(dp(250), dp(250)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(8)
            })
            stack(nameView, 6)
            addView(pill, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(8) })
            stack(detailView, 6)
            stack(actions, 16)
            stack(tiles, 20)
        }
        tabScreen(content, MainActivity::class.java)

        if (permissions.any { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }) requestPermissions(permissions, 1)
    }

    override fun onStart() {
        super.onStart()
        BleService.onStatus = ::showStatus
        Battery.onChange = ::refreshTiles
        showStatus(BleService.state, BleService.status)
        refreshTiles()
    }

    override fun onStop() {
        BleService.onStatus = null
        if (Battery.onChange == ::refreshTiles) Battery.onChange = null
        super.onStop()
    }

    @Suppress("OVERRIDE_DEPRECATION") // plain Activity result: fine for the one pairing screen
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PAIR && resultCode == RESULT_OK) {
            showStatus(BleService.state, BleService.status)
            connect()
        }
    }

    private fun showStatus(state: BleState, text: String) {
        val saved = BleService.savedAddress(this) != null
        val (title, color) = when {
            !saved -> "No watch paired" to Orbit.MUTED
            state == BleState.CONNECTED -> "Connected" to Orbit.ACCENT
            state == BleState.CONNECTING -> "Connecting" to Orbit.WARN
            state == BleState.FAILED -> "Failed" to Orbit.ERROR
            else -> "Not connected" to Orbit.MUTED
        }
        nameView.text = BleService.savedName(this) ?: "Your watch"
        pillText.text = title
        pillText.setTextColor(if (color == Orbit.MUTED) Orbit.INK_SOFT else color)
        pill.background = rounded(Orbit.tint(color, 0x1A), 999, Orbit.tint(color, 0x5A))
        (pillDot.background as GradientDrawable).setColor(color)
        detailView.text = if (saved) text else "Pair your watch to get started."
        detailView.visibility = if (saved && (text == title || text == "Not connected")) View.GONE else View.VISIBLE

        connectButton.text = if (state == BleState.OFF || state == BleState.FAILED) "Connect" else "Disconnect"
        connectButton.visibility = if (saved) View.VISIBLE else View.GONE
        forgetButton.visibility = if (saved) View.VISIBLE else View.GONE
        pairButton.visibility = if (saved) View.GONE else View.VISIBLE

        ring.connected = state == BleState.CONNECTED
        refreshTiles()
    }

    private fun refreshTiles() {
        val now = System.currentTimeMillis()
        val last = Battery.samples.lastOrNull()
        val drain = drainPerDay(Battery.samples.filter { it.at >= now - 7 * 86_400_000L })
        ring.percent = last?.bat
        ring.caption = when {
            last == null -> "no readings yet"
            last.chg -> "charging"
            drain == null -> "watch battery"
            else -> (last.bat / drain).let { if (it >= 1) "about ${it.roundToInt()} days left" else "about ${(it * 24).roundToInt()} h left" }
        }
        ring.invalidate()

        batterySub.text = last?.let { "${it.bat}%${if (it.chg) " · charging" else ""}" } ?: "No readings yet"

        val alarms = Alarms.load(this)
        alarmSub.text = nextAlarm(alarms, now)?.let { (a, _) -> "Next %02d:%02d · %d on".format(a.h, a.m, alarms.count { it.on }) } ?: "None on"

        val granted = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(packageName) == true
        notifySub.text = if (granted) "Access on · pick apps" else "Access needed"
        notifySub.setTextColor(if (granted) Orbit.DIM else Orbit.WARN)
    }

    private fun sub() = label(sizeSp = 12f, dim = true)

    private fun tile(icon: Int, name: String, sub: TextView, onClick: () -> Unit) = vertical().apply {
        card(clickable = true)
        minimumHeight = dp(108)
        addView(ImageView(context).apply {
            setImageResource(icon)
            imageTintList = ColorStateList.valueOf(Orbit.ACCENT)
        }, LinearLayout.LayoutParams(dp(22), dp(22)))
        stack(label(name, 15f, bold = true), 12)
        stack(sub, 2)
        contentDescription = name
        setOnClickListener { onClick() }
    }

    private fun open(cls: Class<out Activity>) =
        startActivity(Intent(this, cls).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))

    private fun showMenu(anchor: View) = PopupMenu(this, anchor).apply {
        menu.add("Logs").setOnMenuItemClickListener { startActivity(Intent(this@MainActivity, LogActivity::class.java)); true }
        menu.add("Debug tools").setOnMenuItemClickListener { startActivity(Intent(this@MainActivity, DebugActivity::class.java)); true }
        menu.add("Notification access").setOnMenuItemClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); true
        }
        menu.add("Pair another watch").setOnMenuItemClickListener {
            startActivityForResult(Intent(this@MainActivity, PairActivity::class.java), PAIR); true
        }
        show()
    }

    // ---- connection --------------------------------------------------------

    private fun connect() {
        if (!btReady { toast(it) }) return
        if (BleService.savedAddress(this) == null) {
            startActivityForResult(Intent(this, PairActivity::class.java), PAIR)
            return
        }
        askBatteryExemption()
        BleService.connect(this)
    }

    private fun forget() {
        AlertDialog.Builder(this)
            .setTitle("Forget this watch?")
            .setMessage("To pair again from scratch, also remove NSW in the phone's Bluetooth settings.")
            .setPositiveButton("Forget") { _, _ ->
                BleService.forget(this)
                showStatus(BleService.state, BleService.status)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /** Without this, Doze can cut the connection while the phone sits idle. */
    private fun askBatteryExemption() {
        if (getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)) return
        startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
        )
    }

    // ---- watch wi-fi -------------------------------------------------------

    /** Not kept on the phone: the watch stores it. On a bad entry it reopens with what was typed. */
    private fun wifiDialog(ssid: String, pass: String, gmt: Int? = null) {
        var offset = gmt
        val ssidInput = EditText(this).boxed().apply { hint = "Network name (SSID)"; isSingleLine = true; setText(ssid) }
        val passInput = EditText(this).boxed().apply {
            hint = "Password"
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(pass)
        }
        val offsetLabel = label(offset?.let { "${gmtLabel(it)} ($it s)" } ?: "GMT offset: not calculated", dim = offset == null)
        val fields = vertical().apply {
            setPadding(dp(24), dp(8), dp(24), 0)
            stack(ssidInput)
            stack(passInput, 10)
            stack(horizontal().apply {
                share(offsetLabel)
                addView(textButton("Calculate") {
                    offset = localGmtOffsetSec().also { offsetLabel.text = "${gmtLabel(it)} ($it s)"; offsetLabel.setTextColor(Orbit.INK) }
                })
            }, 10)
        }
        AlertDialog.Builder(this)
            .setTitle("Watch Wi‑Fi")
            .setMessage("Saving restarts the watch.")
            .setView(fields)
            .setPositiveButton("Save") { _, _ ->
                val s = ssidInput.text.toString()
                val p = passInput.text.toString()
                val g = offset
                wifiError(s, p, g)?.let { toast(it); return@setPositiveButton wifiDialog(s, p, g) }
                if (BleService.state != BleState.CONNECTED) return@setPositiveButton toast("Watch not connected.")
                val err = BleService.send(wifiJson(s, p, g!!), logAs = wifiJson(s, "***", g))
                toast(if (err != null) "Not sent: $err" else "Sent. The watch is restarting.")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private companion object {
        const val PAIR = 2
    }
}

/** Battery ring around the percentage; mint and glowing while connected, grey otherwise. */
private class StatusRing(ctx: Context) : View(ctx) {
    var percent: Int? = null
    var caption = ""
    var connected = false
        set(v) { field = v; invalidate() }

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Orbit.LINE_DIM }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Orbit.LINE_DIM }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Orbit.INK; typeface = MEDIUM; textAlign = Paint.Align.CENTER }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Orbit.DIM; textAlign = Paint.Align.CENTER }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null) // for the arc's shadow-layer glow
        contentDescription = "Watch battery"
    }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val stroke = context.dp(10).toFloat()
        val r = minOf(cx, cy) - stroke * 1.5f
        val color = if (connected) Orbit.ACCENT else Orbit.MUTED

        glow.shader = RadialGradient(cx, cy, minOf(cx, cy), Orbit.tint(color, if (connected) 0x2E else 0x12), 0, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, minOf(cx, cy), glow)

        track.strokeWidth = stroke
        c.drawCircle(cx, cy, r, track)
        percent?.let { p ->
            arc.strokeWidth = stroke
            arc.color = color
            arc.setShadowLayer(if (connected) stroke else 0f, 0f, 0f, Orbit.tint(color, 0x99))
            c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -90f, 360f * p / 100f, false, arc)
        }

        val inner = r - stroke * 1.8f
        disc.style = Paint.Style.FILL
        disc.color = Orbit.SURFACE_DIM
        c.drawCircle(cx, cy, inner, disc)
        disc.style = Paint.Style.STROKE
        disc.strokeWidth = context.dp(1).toFloat()
        disc.color = Orbit.LINE
        c.drawCircle(cx, cy, inner, disc)
        dash.strokeWidth = context.dp(1).toFloat()
        dash.pathEffect = DashPathEffect(floatArrayOf(context.dp(2).toFloat(), context.dp(6).toFloat()), 0f)
        c.drawCircle(cx, cy, inner - context.dp(12), dash)

        small.textSize = context.dp(12).toFloat()
        big.textSize = context.dp(50).toFloat()
        c.drawText("Watch battery", cx, cy - context.dp(34), small)
        c.drawText(percent?.let { "$it%" } ?: "--", cx, cy + context.dp(16), big)
        c.drawText(caption, cx, cy + context.dp(40), small)
        contentDescription = "Watch battery ${percent?.let { "$it%" } ?: "unknown"}, $caption"
    }
}
