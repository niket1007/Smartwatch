package com.nsw.companion.alarm

import android.content.Context
import com.nsw.companion.bluetooth.BleService
import com.nsw.companion.bluetooth.BleState
import com.nsw.companion.log.LogStore
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** At most this many alarms can be on: the watch only ever gets these. */
const val MAX_ON = 5

/**
 * [days]: bits Mon=1 .. Sun=64, 0 = once. [dueAt]: for an on once alarm, when it rings (epoch ms), so the phone
 * switches it off at the same moment the watch drops it.
 */
data class Alarm(val h: Int, val m: Int, val days: Int = 0, val on: Boolean = true, val label: String = "", val dueAt: Long = 0)

/** The line sent to the watch: enabled alarms only. */
fun alarmsJson(list: List<Alarm>): String {
    val arr = JSONArray()
    list.filter { it.on }.forEach {
        arr.put(JSONObject().put("h", it.h).put("m", it.m).put("days", it.days).put("label", it.label.take(20)))
    }
    return JSONObject().put("type", "alarm").put("list", arr).toString()
}

/** Next time h:m comes round after [now]. */
fun nextDue(h: Int, m: Int, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
    val n = ZonedDateTime.ofInstant(Instant.ofEpochMilli(now), zone)
    var t = n.withHour(h).withMinute(m).withSecond(0).withNano(0)
    if (!t.isAfter(n)) t = t.plusDays(1)
    return t.toInstant().toEpochMilli()
}

/** When [a] next rings after [now], honouring its repeat days; null if it is off. */
fun nextRing(a: Alarm, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
    if (!a.on) return null
    var t = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nextDue(a.h, a.m, now, zone)), zone)
    if (a.days != 0) {
        while (a.days and (1 shl (t.dayOfWeek.value - 1)) == 0) t = t.plusDays(1) // ends within 7 days: days != 0
    }
    return t.toInstant().toEpochMilli()
}

/** The alarm that rings soonest and when, or null if none is on. */
fun nextAlarm(list: List<Alarm>, now: Long, zone: ZoneId = ZoneId.systemDefault()) =
    list.mapNotNull { a -> nextRing(a, now, zone)?.let { a to it } }.minByOrNull { it.second }

/** Call after a change that may switch a once alarm on or move its time: sets when it rings. */
fun Alarm.armed(now: Long, zone: ZoneId = ZoneId.systemDefault()) =
    if (on && days == 0) copy(dueAt = nextDue(h, m, now, zone)) else this

/** Once alarms whose time has passed are off: the watch already rang and dropped them. */
fun expire(list: List<Alarm>, now: Long) =
    list.map { if (it.on && it.days == 0 && it.dueAt <= now) it.copy(on = false) else it }

/** True if no other alarm can be switched on. */
fun full(list: List<Alarm>) = list.count { it.on } >= MAX_ON

fun daysText(days: Int) = when (days) {
    0 -> "Once"
    127 -> "Every day"
    31 -> "Weekdays"
    96 -> "Weekends"
    else -> listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").filterIndexed { i, _ -> days and (1 shl i) != 0 }.joinToString(" ")
}

fun toStore(list: List<Alarm>): String = JSONArray().apply {
    list.forEach {
        put(JSONObject().put("h", it.h).put("m", it.m).put("days", it.days).put("on", it.on)
            .put("label", it.label).put("dueAt", it.dueAt))
    }
}.toString()

fun fromStore(s: String): List<Alarm> {
    val arr = JSONArray(s)
    return (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        Alarm(o.getInt("h"), o.getInt("m"), o.getInt("days"), o.getBoolean("on"), o.getString("label"), o.getLong("dueAt"))
    }
}

/** The phone holds the alarm list; the watch gets the enabled ones on `sync` and on every change. */
object Alarms {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("alarms", Context.MODE_PRIVATE)

    fun load(ctx: Context): List<Alarm> =
        expire(fromStore(prefs(ctx).getString("list", null) ?: "[]"), System.currentTimeMillis())

    /** Save and push to the watch if it's connected. Main thread only. */
    fun save(ctx: Context, list: List<Alarm>) {
        prefs(ctx).edit().putString("list", toStore(list)).apply()
        if (BleService.state == BleState.CONNECTED) BleService.send(alarmsJson(list))
    }

    /** The watch sent {"type":"alarm","act":...}. */
    fun onWatch(ctx: Context, act: String) {
        if (act.equals("sync", ignoreCase = true)) BleService.send(alarmsJson(load(ctx)))
        else LogStore.phone("Unknown alarm act from watch: $act")
    }
}
