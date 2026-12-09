package com.nsw.companion

import com.nsw.companion.nav.navAction
import com.nsw.companion.nav.navJson
import com.nsw.companion.nav.parseDistance
import com.nsw.companion.nav.parseEta
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavTest {
    @Test fun jsonFields() {
        val j = JSONObject(navJson("High St towards Null St", 966, "continue", "08:39"))
        assertEquals("nav", j.getString("type"))
        assertEquals("High St towards Null St", j.getString("instr"))
        assertEquals(966, j.getInt("distance"))
        assertEquals("continue", j.getString("action"))
        assertEquals("08:39", j.getString("eta"))
    }

    @Test fun distance() {
        assertEquals(966, parseDistance("966 m"))
        assertEquals(1200, parseDistance("1.2 km"))
        assertEquals(1500, parseDistance("1,5 km"))
        assertEquals(805, parseDistance("0.5 mi"))
        assertEquals(152, parseDistance("500 ft"))
        assertNull(parseDistance("Turn left onto Main St"))
    }

    @Test fun eta() {
        assertEquals("08:39", parseEta("10 min · 2.3 km · 08:39 ETA"))
        assertEquals("20:39", parseEta("8:39 pm ETA"))
        assertEquals("00:05", parseEta("ETA 12:05 AM"))
        assertEquals("", parseEta("10 min"))
    }

    @Test fun action() {
        assertEquals("continue", navAction("High St towards Null St"))
        assertEquals("left", navAction("Turn left onto Main St"))
        assertEquals("right_slight", navAction("Slight right"))
        assertEquals("left_sharp", navAction("Sharp left onto Elm St"))
        assertEquals("keep_left", navAction("Keep left at the fork"))
        assertEquals("uturn_left", navAction("Make a U-turn"))
        assertEquals("uturn_right", navAction("Make a U-turn to the right"))
        assertEquals("roundabout_right", navAction("At the roundabout, take the 2nd exit on the right"))
        assertEquals("roundabout_straight", navAction("At the roundabout, continue straight"))
        assertEquals("roundabout_straight", navAction("At the roundabout, take the 2nd exit"))
        assertEquals("roundabout_uturn", navAction("At the roundabout, make a U-turn"))
        assertEquals("offroute", navAction("Rerouting…"))
        assertEquals("finish", navAction("Arrive at destination"))
    }
}
