package com.nsw.companion

import com.nsw.companion.battery.Sample
import com.nsw.companion.battery.drainPerDay
import com.nsw.companion.battery.fromLine
import com.nsw.companion.battery.parseStatus
import com.nsw.companion.battery.toLine
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryTest {
    @Test fun parse() {
        assertEquals(Sample(5, 42, true), parseStatus(JSONObject("""{"type":"status","bat":42,"chg":1}"""), 5))
        assertEquals(Sample(5, 0, false), parseStatus(JSONObject("""{"type":"status","bat":0,"chg":0}"""), 5))
        assertNull(parseStatus(JSONObject("""{"type":"status","chg":1}"""), 5))
        assertNull(parseStatus(JSONObject("""{"type":"status","bat":101,"chg":0}"""), 5))
    }

    @Test fun drain() {
        val h = 3_600_000L
        // 10 % over 12 h off the charger, then a charge (ignored) = 20 %/day.
        val s = listOf(Sample(0, 80, false), Sample(12 * h, 70, false), Sample(13 * h, 90, true), Sample(14 * h, 100, false))
        assertEquals(20.0, drainPerDay(s)!!, 0.001)
        assertNull(drainPerDay(listOf(Sample(0, 80, false), Sample(h / 2, 79, false)))) // too short
        assertNull(drainPerDay(emptyList()))
    }

    @Test fun storeRoundTrip() {
        val s = Sample(1765260000000, 87, true)
        assertEquals(s, fromLine(toLine(s)))
        assertNull(fromLine("garbage"))
    }
}
