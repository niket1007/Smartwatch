package com.nsw.companion.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import com.nsw.companion.bluetooth.BleService
import com.nsw.companion.log.LogStore
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** The JSON line sent to the watch. temp/hi/lo in °C, hum and rain in %, wind in km/h. */
fun weatherJson(
    temp: Double, hi: Double, lo: Double, hum: Double, rain: Double, wind: Double, txt: String, loc: String,
): String =
    JSONObject()
        .put("type", "weather")
        .put("temp", temp)
        .put("hi", hi)
        .put("lo", lo)
        .put("hum", hum)
        .put("rain", rain)
        .put("wind", wind)
        .put("txt", txt)
        .put("loc", loc.take(32))
        .toString()

/** An Open-Meteo forecast response (see [Weather.url]) as the watch line. */
fun weatherJson(r: JSONObject, loc: String): String {
    val c = r.getJSONObject("current")
    val d = r.getJSONObject("daily")
    return weatherJson(
        temp = c.getDouble("temperature_2m"),
        hi = d.getJSONArray("temperature_2m_max").getDouble(0),
        lo = d.getJSONArray("temperature_2m_min").getDouble(0),
        hum = c.getDouble("relative_humidity_2m"),
        rain = d.getJSONArray("precipitation_probability_max").optDouble(0, 0.0), // null in some regions
        wind = c.getDouble("wind_speed_10m"),
        txt = wmoText(c.getInt("weather_code")),
        loc = loc,
    )
}

/** WMO weather code (what Open-Meteo returns) as short text for the watch. */
fun wmoText(code: Int): String = when (code) {
    0 -> "Clear"
    1 -> "Mostly clear"
    2 -> "Partly cloudy"
    3 -> "Overcast"
    45, 48 -> "Fog"
    in 51..57 -> "Drizzle"
    in 61..67 -> "Rain"
    in 71..77, 85, 86 -> "Snow"
    in 80..82 -> "Showers"
    in 95..99 -> "Thunderstorm"
    else -> "Unknown"
}

/** Watch asks {"type":"weather"} -> phone location -> Open-Meteo (free, no key) -> watch line. */
object Weather {
    private val main = Handler(Looper.getMainLooper())
    /** Used when a fresh fix fails, e.g. location briefly unavailable. */
    private var lastLocation: Location? = null

    // °C and km/h are Open-Meteo's defaults; timezone=auto makes "daily" the local day.
    fun url(lat: Double, lon: Double) = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
        "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m" +
        "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
        "&timezone=auto&forecast_days=1"

    /** The watch asked: fetch and send, or log why not. */
    fun onWatch(ctx: Context) = fetch(ctx) { r ->
        r.onSuccess { BleService.send(it) }.onFailure { LogStore.phone("Weather failed: ${it.message}") }
    }

    /** Fetch the current weather as the watch line. [done] runs on the main thread. */
    @SuppressLint("MissingPermission") // checked first
    fun fetch(ctx: Context, done: (Result<String>) -> Unit) {
        if (ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return done(Result.failure(Exception("Location permission not granted")))
        }
        val lm = ctx.getSystemService(LocationManager::class.java)
        val provider = if (lm.hasProvider(LocationManager.FUSED_PROVIDER)) LocationManager.FUSED_PROVIDER
                       else LocationManager.NETWORK_PROVIDER
        try {
            lm.getCurrentLocation(provider, null, ctx.mainExecutor) { now ->
                val loc = now ?: lastLocation ?: runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
                if (loc == null) return@getCurrentLocation done(Result.failure(Exception("No location (is phone location on?)")))
                lastLocation = loc
                thread {
                    val result = runCatching { download(ctx, loc) }
                    main.post { done(result) }
                }
            }
        } catch (e: Exception) { // provider missing, or location blocked while the app is in the background
            done(Result.failure(e))
        }
    }

    private fun download(ctx: Context, loc: Location): String {
        val conn = URL(url(loc.latitude, loc.longitude)).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        val body = try { conn.inputStream.bufferedReader().readText() } finally { conn.disconnect() }
        return weatherJson(JSONObject(body), placeName(ctx, loc))
    }

    @Suppress("DEPRECATION") // the listener version needs API 33; this runs on a worker thread anyway
    private fun placeName(ctx: Context, loc: Location): String = runCatching {
        Geocoder(ctx).getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()
            ?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
    }.getOrNull().orEmpty()
}
