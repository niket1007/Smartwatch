package com.nsw.companion

import com.nsw.companion.wifi.wifiError
import com.nsw.companion.wifi.wifiJson
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WifiTest {
    @Test fun jsonFields() {
        val j = JSONObject(wifiJson("Home \"5G\"", "pa\\ss word"))
        assertEquals("wifi", j.getString("type"))
        assertEquals("Home \"5G\"", j.getString("ssid"))
        assertEquals("pa\\ss word", j.getString("pass"))
    }

    @Test fun validation() {
        assertNull(wifiError("Home", "12345678"))
        assertNull(wifiError("Cafe", ""))
        assertNotNull(wifiError("", "12345678"))
        assertNotNull(wifiError("x".repeat(33), "12345678"))
        assertNotNull(wifiError("Home", "1234567"))
        assertNotNull(wifiError("Home", "x".repeat(64)))
    }
}
