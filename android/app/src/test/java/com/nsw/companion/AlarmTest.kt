package com.nsw.companion

import com.nsw.companion.alarm.Alarm
import com.nsw.companion.alarm.alarmsJson
import com.nsw.companion.alarm.armed
import com.nsw.companion.alarm.daysText
import com.nsw.companion.alarm.expire
import com.nsw.companion.alarm.fromStore
import com.nsw.companion.alarm.full
import com.nsw.companion.alarm.nextAlarm
import com.nsw.companion.alarm.nextRing
import com.nsw.companion.alarm.toStore
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(h: Int, m: Int, day: Int = 8) = ZonedDateTime.of(2026, 12, day, h, m, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun onlyEnabledAreSent() {
        val j = JSONObject(alarmsJson(listOf(
            Alarm(7, 30, 31, true, "Work and a very long label"),
            Alarm(9, 0, 0, false),
        )))
        assertEquals("alarm", j.getString("type"))
        val list = j.getJSONArray("list")
        assertEquals(1, list.length())
        val a = list.getJSONObject(0)
        assertEquals(7, a.getInt("h"))
        assertEquals(30, a.getInt("m"))
        assertEquals(31, a.getInt("days"))
        assertEquals("Work and a very long", a.getString("label"))
        assertEquals(4, a.length()) // no on / dueAt
        assertEquals(0, JSONObject(alarmsJson(emptyList())).getJSONArray("list").length())
    }

    @Test fun onceAlarmDueTodayOrTomorrow() {
        assertEquals(at(9, 0), Alarm(9, 0).armed(at(8, 0), zone).dueAt)
        assertEquals(at(7, 0, 9), Alarm(7, 0).armed(at(8, 0), zone).dueAt)
        assertEquals(at(8, 0, 9), Alarm(8, 0).armed(at(8, 0), zone).dueAt) // same minute: tomorrow
        assertEquals(0, Alarm(9, 0, days = 1).armed(at(8, 0), zone).dueAt) // repeating: not needed
    }

    @Test fun onceAlarmTurnsOffAfterItRings() {
        val once = Alarm(9, 0).armed(at(8, 0), zone)
        val daily = Alarm(9, 0, 127)
        assertTrue(expire(listOf(once), at(8, 59))[0].on)
        assertFalse(expire(listOf(once), at(9, 0))[0].on)
        assertTrue(expire(listOf(daily), at(10, 0))[0].on)
        assertEquals(0, JSONObject(alarmsJson(expire(listOf(once), at(9, 1)))).getJSONArray("list").length())
    }

    @Test fun nextRingHonoursDays() {
        val now = at(9, 0) // Tue 8 Dec 2026
        assertEquals(at(6, 30, 9), nextRing(Alarm(6, 30, 31), now, zone)) // weekdays: Wed
        assertEquals(at(8, 0, 12), nextRing(Alarm(8, 0, 96), now, zone)) // weekends: Sat
        assertEquals(at(10, 0), nextRing(Alarm(10, 0), now, zone)) // once: today
        assertEquals(null, nextRing(Alarm(10, 0, on = false), now, zone))
        val list = listOf(Alarm(8, 0, 96), Alarm(6, 30, 31), Alarm(7, 0, on = false))
        assertEquals(list[1], nextAlarm(list, now, zone)?.first)
        assertEquals(null, nextAlarm(emptyList(), now, zone))
    }

    @Test fun maxFiveOn() {
        assertFalse(full(List(4) { Alarm(it, 0) } + List(3) { Alarm(it, 0, on = false) }))
        assertTrue(full(List(5) { Alarm(it, 0) }))
    }

    @Test fun storeRoundTrip() {
        val list = listOf(Alarm(7, 30, 31, true, "Work", 0), Alarm(23, 59, 0, false, "", 123))
        assertEquals(list, fromStore(toStore(list)))
    }

    @Test fun days() {
        assertEquals("Once", daysText(0))
        assertEquals("Weekdays", daysText(31))
        assertEquals("Mon Wed Sun", daysText(1 or 4 or 64))
    }
}
