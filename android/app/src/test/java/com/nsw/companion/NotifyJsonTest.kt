package com.nsw.companion

import com.nsw.companion.notify.notifyJson
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class NotifyJsonTest {
    @Test fun fieldsAndGroup() {
        val j = JSONObject(notifyJson(7, "WhatsApp", "Alice", "Hi \"you\"\nbye", "Calls"))
        assertEquals("notify", j.getString("type"))
        assertEquals(7, j.getInt("id"))
        assertEquals("Calls", j.getString("group_name"))
        assertEquals("Hi \"you\"\nbye", j.getString("body"))
    }

    @Test fun unknownGroupFallsBackAndLongTextIsCut() {
        val j = JSONObject(notifyJson(1, "a", "t".repeat(500), "b".repeat(500), "Nope"))
        assertEquals("Others", j.getString("group_name"))
        assertEquals(64, j.getString("title").length)
        assertEquals(200, j.getString("body").length)
    }
}
