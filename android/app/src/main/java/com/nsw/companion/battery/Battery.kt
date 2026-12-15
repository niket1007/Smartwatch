package com.nsw.companion.battery

import android.content.Context
import org.json.JSONObject
import java.io.File

/** One reading from the watch: [at] epoch ms, [bat] 0–100 %, [chg] charging. */
data class Sample(val at: Long, val bat: Int, val chg: Boolean)

/** A `status` line from the watch as a sample, or null if it has no usable `bat`. */
fun parseStatus(json: JSONObject, at: Long): Sample? {
    if (!json.has("bat")) return null
    val bat = json.optInt("bat", -1).takeIf { it in 0..100 } ?: return null
    return Sample(at, bat, json.optInt("chg") == 1)
}

/**
 * Average % lost per day while off the charger: drops between consecutive readings, over the time they took.
 * Null with under an hour of discharge or no drop.
 */
fun drainPerDay(s: List<Sample>): Double? {
    var drop = 0
    var ms = 0L
    for (i in 1 until s.size) {
        val a = s[i - 1]
        val b = s[i]
        if (a.chg || b.chg || b.bat > a.bat) continue // charging, or charged between readings
        drop += a.bat - b.bat
        ms += b.at - a.at
    }
    if (ms < 3_600_000 || drop == 0) return null
    return drop * 86_400_000.0 / ms
}

fun toLine(s: Sample) = "${s.at},${s.bat},${if (s.chg) 1 else 0}"

fun fromLine(line: String): Sample? {
    val p = line.split(',')
    if (p.size != 3) return null
    return Sample(p[0].toLongOrNull() ?: return null, p[1].toIntOrNull() ?: return null, p[2] == "1")
}

/**
 * Battery history from the watch's `status` lines, kept in filesDir/battery.csv so it survives restarts.
 * Main thread only. The file is tiny (~20 bytes a line), so it's read and written on the main thread.
 */
object Battery {
    private const val MAX_SAMPLES = 20_000 // ponytail: drop-oldest cap; downsample if the watch sends very often

    val samples = ArrayList<Sample>()

    /** Set by the visible battery screen; called after every change. */
    var onChange: (() -> Unit)? = null

    private var file: File? = null

    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.filesDir, "battery.csv")
        file = f
        if (f.exists()) samples.addAll(f.readLines().mapNotNull(::fromLine).takeLast(MAX_SAMPLES))
    }

    fun onWatch(ctx: Context, json: JSONObject) {
        init(ctx)
        val s = parseStatus(json, System.currentTimeMillis()) ?: return
        samples += s
        val f = file!!
        if (samples.size > MAX_SAMPLES) {
            samples.subList(0, samples.size - MAX_SAMPLES).clear()
            f.writeText(samples.joinToString("") { toLine(it) + "\n" })
        } else f.appendText(toLine(s) + "\n")
        onChange?.invoke()
    }

    fun clear() {
        samples.clear()
        file?.delete()
        onChange?.invoke()
    }
}
