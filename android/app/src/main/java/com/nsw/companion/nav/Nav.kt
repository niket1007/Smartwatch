package com.nsw.companion.nav

import android.app.Notification
import android.service.notification.StatusBarNotification
import com.nsw.companion.bluetooth.BleService
import com.nsw.companion.log.LogStore
import org.json.JSONObject

private const val MAPS = "com.google.android.apps.maps"
private const val INSTR_MAX = 64

/** The JSON line sent to the watch. [distance] in metres. */
fun navJson(instr: String, distance: Int, action: String, eta: String): String =
    JSONObject()
        .put("type", "nav")
        .put("instr", instr.take(INSTR_MAX))
        .put("distance", distance)
        .put("action", action)
        .put("eta", eta)
        .toString()

private val DIST = Regex("""(\d+(?:[.,]\d+)?)\s*(km|m|mi|ft|yd)\b""", RegexOption.IGNORE_CASE)

/** "966 m", "1.2 km", "0.5 mi", "500 ft" -> metres. Null if [s] holds no distance. */
fun parseDistance(s: String): Int? {
    val m = DIST.find(s) ?: return null
    val n = m.groupValues[1].replace(',', '.').toDouble()
    val factor = when (m.groupValues[2].lowercase()) {
        "km" -> 1000.0; "mi" -> 1609.344; "ft" -> 0.3048; "yd" -> 0.9144; else -> 1.0
    }
    return Math.round(n * factor).toInt()
}

private val ETA = Regex("""(\d{1,2}):(\d{2})\s*([ap]\.?m\.?)?""", RegexOption.IGNORE_CASE)

/** "10 min · 2 km · 8:39 pm ETA" -> "20:39". Empty if [s] holds no time. */
fun parseEta(s: String): String {
    val m = ETA.find(s) ?: return ""
    var h = m.groupValues[1].toInt()
    val pm = m.groupValues[3].lowercase().startsWith("p")
    if (m.groupValues[3].isNotEmpty()) h = h % 12 + if (pm) 12 else 0
    return "%02d:%s".format(h, m.groupValues[2])
}

/** Every action the watch has an icon for, the same names as its firmware. */
val NAV_ACTIONS = listOf(
    "continue", "left", "left_slight", "left_sharp", "right", "right_slight", "right_sharp", "keep_left",
    "keep_right", "uturn_left", "uturn_right", "offroute", "roundabout_left", "roundabout_right",
    "roundabout_straight", "roundabout_uturn", "finish",
)

/** Watch action from the instruction text. ponytail: English keywords only; Maps' arrow icon would be locale-proof. */
fun navAction(instr: String): String {
    val s = instr.lowercase()
    val uturn = "u-turn" in s || "make a u" in s || "turn around" in s
    val side = when {
        "right" in s -> "right"
        "left" in s -> "left"
        else -> null
    }
    // Names match the watch firmware's icon table exactly.
    return when {
        "arrive" in s || "destination" in s -> "finish"
        "rerout" in s || "off route" in s -> "offroute"
        "roundabout" in s -> when {
            uturn -> "roundabout_uturn"
            side == null || "straight" in s -> "roundabout_straight"
            else -> "roundabout_$side"
        }
        uturn -> "uturn_${side ?: "left"}"
        side == null -> "continue"
        "slight" in s -> "${side}_slight"
        "sharp" in s -> "${side}_sharp"
        "keep" in s || "stay" in s -> "keep_$side"
        else -> side
    }
}

/**
 * Google Maps turn-by-turn -> watch, read from Maps' ongoing navigation notification (Maps has no public nav API).
 * Main thread only.
 */
object Nav {
    private var last: String? = null

    fun isNav(sbn: StatusBarNotification) =
        sbn.packageName == MAPS && sbn.notification.category == Notification.CATEGORY_NAVIGATION

    fun posted(sbn: StatusBarNotification) {
        val e = sbn.notification.extras
        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = e.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val sub = e.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        // Maps puts the distance in one of title/text and the instruction in the other; which one varies by version.
        val instr = if (parseDistance(title) != null && text.isNotEmpty()) text else title
        val json = navJson(instr, parseDistance("$title $text") ?: 0, navAction(instr), parseEta(sub))
        if (json == last) return
        last = json
        LogStore.phone("Maps: [$title] [$text] [$sub]") // raw fields, to tune the parsing above
        BleService.send(json)
    }

    /** Navigation ended: an empty nav line tells the watch to close its screen. */
    fun removed() {
        if (last == null) return
        last = null
        BleService.send(JSONObject().put("type", "nav").toString())
    }

    fun resend() {
        BleService.send(last ?: return)
    }
}
