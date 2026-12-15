package com.nsw.companion

import com.nsw.companion.wifi.gmtLabel
import com.nsw.companion.wifi.wifiError
import com.nsw.companion.wifi.wifiJson
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WifiTest {
    @Test fun jsonFields() {
        val j = JSONObject(wifiJson("Home \"5G\"", "pa\\ss word", 19800))
        assertEquals("wifi", j.getString("type"))
        assertEquals("Home \"5G\"", j.getString("ssid"))
        assertEquals("pa\\ss word", j.getString("pass"))
        assertEquals(19800, j.getInt("gmt_offset_sec"))
    }

    @Test fun validation() {
        assertNull(wifiError("Home", "12345678", 19800))
        assertNull(wifiError("Home", "12345678", -18000))
        assertNotNull(wifiError("", "12345678", 0))
        assertNotNull(wifiError("   ", "12345678", 0))
        assertNotNull(wifiError("Cafe", "", 0))
        assertNotNull(wifiError("x".repeat(33), "12345678", 0))
        assertNotNull(wifiError("Home", "1234567", 0))
        assertNotNull(wifiError("Home", "x".repeat(64), 0))
        assertNotNull(wifiError("Home", "12345678", null))
        assertNotNull(wifiError("Home", "12345678", 15 * 3600))
    }

    @Test fun label() {
        assertEquals("GMT+05:30", gmtLabel(19800))
        assertEquals("GMT-03:30", gmtLabel(-12600))
        assertEquals("GMT+00:00", gmtLabel(0))
    }
}
