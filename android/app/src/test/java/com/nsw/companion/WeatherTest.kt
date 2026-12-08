package com.nsw.companion

import com.nsw.companion.weather.weatherJson
import com.nsw.companion.weather.wmoText
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherTest {
    @Test fun openMeteoToWatchLine() {
        val r = JSONObject("""{
            "current":{"temperature_2m":24.3,"relative_humidity_2m":62,"weather_code":2,"wind_speed_10m":11.2},
            "daily":{"temperature_2m_max":[29.1],"temperature_2m_min":[18.6],"precipitation_probability_max":[null]}}""")
        val j = JSONObject(weatherJson(r, "Pune"))
        assertEquals("weather", j.getString("type"))
        assertEquals(24.3, j.getDouble("temp"), 0.0)
        assertEquals(29.1, j.getDouble("hi"), 0.0)
        assertEquals(18.6, j.getDouble("lo"), 0.0)
        assertEquals(62.0, j.getDouble("hum"), 0.0)
        assertEquals(0.0, j.getDouble("rain"), 0.0) // null probability -> 0
        assertEquals(11.2, j.getDouble("wind"), 0.0)
        assertEquals("Partly cloudy", j.getString("txt"))
        assertEquals("Pune", j.getString("loc"))
        assertEquals(9, j.length())
    }

    @Test fun wmoCodes() {
        assertEquals("Clear", wmoText(0))
        assertEquals("Rain", wmoText(63))
        assertEquals("Showers", wmoText(81))
        assertEquals("Snow", wmoText(86))
        assertEquals("Thunderstorm", wmoText(95))
        assertEquals("Unknown", wmoText(4))
    }
}
