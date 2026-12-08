package com.nsw.companion.call

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.PhoneLookup
import android.telecom.TelecomManager
import android.telephony.TelephonyManager.EXTRA_STATE
import com.nsw.companion.bluetooth.BleService
import com.nsw.companion.log.LogStore
import org.json.JSONObject

// Values of TelephonyManager.EXTRA_STATE_*, which are not compile-time constants (null in JVM unit tests).
private const val EXTRA_STATE_IDLE = "IDLE"
private const val EXTRA_STATE_RINGING = "RINGING"
private const val EXTRA_STATE_OFFHOOK = "OFFHOOK"

/** The JSON line sent to the watch. */
fun callJson(status: String, number: String, name: String): String =
    JSONObject()
        .put("type", "call")
        .put("status", status)
        .put("name", name.take(32))
        .put("number", number)
        .toString()

/** Android phone state change [prev] -> [now] (EXTRA_STATE_* values) as the watch's status, or null for no change. */
fun callStatus(prev: String, now: String): String? = when {
    prev == now -> null
    now == EXTRA_STATE_RINGING -> "INCOMING"
    now == EXTRA_STATE_OFFHOOK -> if (prev == EXTRA_STATE_RINGING) "ACCEPT" else "OUTGOING"
    else -> "END" // declined, missed or hung up
}

/** Phone call state -> watch, and the watch's ACCEPT / END -> phone. */
object Calls {
    @Suppress("DEPRECATION") // still the only way to get the number without being the dialer app
    private val NUMBER = android.telephony.TelephonyManager.EXTRA_INCOMING_NUMBER
    private var lastState = EXTRA_STATE_IDLE
    /** The last status line while a call is ringing or ongoing, null when idle. Resent when the watch reconnects. */
    private var current: String? = null

    /**
     * Registered by BleService while it runs. Needs READ_PHONE_STATE; READ_CALL_LOG adds the number,
     * READ_CONTACTS the name.
     */
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            // With READ_CALL_LOG, Android sends each change twice, once without the number: use only the one with it.
            if (granted(ctx, Manifest.permission.READ_CALL_LOG) && !intent.hasExtra(NUMBER)) return
            val state = intent.getStringExtra(EXTRA_STATE) ?: return
            val status = callStatus(lastState, state) ?: return
            lastState = state
            val number = intent.getStringExtra(NUMBER).orEmpty()
            val json = callJson(status, number, contactName(ctx, number))
            current = if (status == "END") null else json
            BleService.send(json)
        }
    }

    /** The watch just connected: if a call is ringing or ongoing, tell it, so its call screen matches the phone. */
    fun resend() {
        BleService.send(current ?: return)
    }

    /** [act] from the watch: ACCEPT answers a ringing call, END rejects a ringing call or hangs up an ongoing one. */
    @SuppressLint("MissingPermission") // SecurityException below covers ANSWER_PHONE_CALLS not granted
    @Suppress("DEPRECATION") // deprecated but still working for apps holding ANSWER_PHONE_CALLS
    fun onWatch(ctx: Context, act: String) {
        val telecom = ctx.getSystemService(TelecomManager::class.java)
        try {
            when (act.uppercase()) {
                "ACCEPT" -> telecom.acceptRingingCall()
                "END" -> if (!telecom.endCall()) LogStore.phone("END: no call to end")
                else -> LogStore.phone("Unknown call command: $act")
            }
        } catch (e: SecurityException) {
            LogStore.phone("Call $act failed: ${e.message}")
        }
    }

    private fun contactName(ctx: Context, number: String): String {
        if (number.isEmpty() || !granted(ctx, Manifest.permission.READ_CONTACTS)) return ""
        val uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        return ctx.contentResolver.query(uri, arrayOf(PhoneLookup.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            .orEmpty()
    }

    private fun granted(ctx: Context, p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
}
