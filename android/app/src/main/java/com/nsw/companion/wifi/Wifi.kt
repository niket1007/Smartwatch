package com.nsw.companion.wifi

import org.json.JSONObject
import java.util.TimeZone
import kotlin.math.abs

/** The line that hands the watch its Wi-Fi network and UTC offset. The watch saves it and restarts. */
fun wifiJson(ssid: String, pass: String, gmtOffsetSec: Int): String =
    JSONObject().put("type", "wifi").put("ssid", ssid).put("pass", pass)
        .put("gmt_offset_sec", gmtOffsetSec).toString()

/** The phone's current UTC offset, DST included. Android sets the zone from the network/location when auto time zone is on. */
fun localGmtOffsetSec(): Int = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 1000

/** 19800 -> "GMT+05:30". */
fun gmtLabel(sec: Int): String = "GMT%s%02d:%02d".format(if (sec < 0) "-" else "+", abs(sec) / 3600, abs(sec) % 3600 / 60)

/** Null if the watch can use these, else why not. All fields required: SSID 1–32 bytes, password 8–63 chars (WPA), offset calculated. */
fun wifiError(ssid: String, pass: String, gmtOffsetSec: Int?): String? = when {
    ssid.isBlank() -> "Enter the network name."
    ssid.toByteArray().size > 32 -> "Network name is too long (max 32 bytes)."
    pass.isEmpty() -> "Enter the password."
    pass.length !in 8..63 -> "Password must be 8–63 characters."
    gmtOffsetSec == null -> "Tap Calculate to set the GMT offset."
    gmtOffsetSec !in -12 * 3600..14 * 3600 -> "GMT offset out of range."
    else -> null
}
