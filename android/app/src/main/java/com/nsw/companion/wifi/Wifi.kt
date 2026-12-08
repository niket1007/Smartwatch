package com.nsw.companion.wifi

import org.json.JSONObject

/** The line that hands the watch its Wi-Fi network. The watch saves it and restarts. */
fun wifiJson(ssid: String, pass: String): String =
    JSONObject().put("type", "wifi").put("ssid", ssid).put("pass", pass).toString()

/** Null if the watch can use these, else why not. SSID 1–32 bytes; password empty (open network) or 8–63 chars (WPA). */
fun wifiError(ssid: String, pass: String): String? = when {
    ssid.isEmpty() -> "Enter the network name."
    ssid.toByteArray().size > 32 -> "Network name is too long (max 32 bytes)."
    pass.isNotEmpty() && pass.length !in 8..63 -> "Password must be 8–63 characters, or empty for an open network."
    else -> null
}
