package com.nsw.companion.notify

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import com.nsw.companion.bluetooth.BleService
import com.nsw.companion.call.callJson
import com.nsw.companion.log.LogStore
import com.nsw.companion.music.musicJson
import com.nsw.companion.nav.NAV_ACTIONS
import com.nsw.companion.nav.navJson
import com.nsw.companion.ui.filledButton
import com.nsw.companion.ui.horizontal
import com.nsw.companion.ui.label
import com.nsw.companion.ui.padForSystemBars
import com.nsw.companion.ui.share
import com.nsw.companion.ui.stack
import com.nsw.companion.ui.textButton
import com.nsw.companion.ui.vertical
import com.nsw.companion.weather.Weather
import com.nsw.companion.weather.weatherJson
import android.widget.ScrollView
import org.json.JSONObject

/** Send a made-up app notification, call, weather, music or nav line to the watch, through the same path as real ones. */
class DebugActivity : Activity() {
    private var nextId = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LogStore.init(this)

        fun input(hint: String, text: String = "") = EditText(this).apply {
            this.hint = hint
            setText(text)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        val src = input("App name", "Test app")
        val title = input("Title", "Hello")
        val body = input("Body", "This is a mock notification")
        val group = groupSpinner(Groups.DEFAULT)
        val result = label(dim = true)

        val column = vertical().apply {
            stack(label("Debug: mock notification", 26f, bold = true))
            stack(label("Sent to the watch like a real one. Skips the enabled-app filter.", dim = true), 4)
            stack(src, 16)
            stack(title, 8)
            stack(body, 8)
            stack(label("Group", dim = true), 16)
            stack(group)
            stack(filledButton("Send") {
                val err = BleService.send(
                    notifyJson(nextId++, src.text.toString(), title.text.toString(), body.text.toString(),
                        Groups.ALL[group.selectedItemPosition])
                )
                result.text = err ?: "Sent. See Logs."
            }, 16)
            stack(result, 8)

            // Mock call: one button per status, in the order a real call goes. The watch's ACCEPT / END
            // replies show in Logs; with no real call they only log "no call to end".
            val callName = input("Caller name", "Alice")
            val callNumber = input("Number", "+491234")
            val callResult = label(dim = true)
            fun callButton(status: String) = textButton(status) {
                val err = BleService.send(callJson(status, callNumber.text.toString(), callName.text.toString()))
                callResult.text = err ?: "Sent $status. See Logs."
            }
            stack(label("Debug: mock call", 26f, bold = true), 32)
            stack(label("Sent to the watch like a real call status.", dim = true), 4)
            stack(callName, 16)
            stack(callNumber, 8)
            stack(horizontal().apply {
                listOf("INCOMING", "ACCEPT", "OUTGOING", "END").forEach { share(callButton(it)) }
            }, 16)
            stack(callResult, 8)

            // Mock weather: edit and send, or Fetch to fill the fields from the real location + Open-Meteo.
            val w = linkedMapOf(
                "temp" to input("Temp °C", "24.3"), "hi" to input("High °C", "29"), "lo" to input("Low °C", "18"),
                "hum" to input("Humidity %", "62"), "rain" to input("Rain %", "40"), "wind" to input("Wind km/h", "11"),
                "txt" to input("Condition", "Partly cloudy"), "loc" to input("Location", "Pune"),
            )
            val weatherResult = label(dim = true)
            fun num(k: String) = w.getValue(k).text.toString().toDoubleOrNull() ?: 0.0
            stack(label("Debug: weather", 26f, bold = true), 32)
            stack(label("Fetch fills the fields from the phone's location. Send sends what is in them.", dim = true), 4)
            w.values.forEachIndexed { i, field -> stack(field, if (i == 0) 16 else 8) }
            stack(horizontal().apply {
                share(textButton("Fetch") {
                    weatherResult.text = "Fetching..."
                    Weather.fetch(this@DebugActivity) { r ->
                        r.onSuccess { json ->
                            val j = JSONObject(json)
                            w.forEach { (k, field) -> field.setText(j.optString(k)) }
                            weatherResult.text = "Fetched: $json"
                        }.onFailure { weatherResult.text = "Fetch failed: ${it.message}" }
                    }
                })
                share(filledButton("Send") {
                    val err = BleService.send(weatherJson(num("temp"), num("hi"), num("lo"), num("hum"), num("rain"),
                        num("wind"), w.getValue("txt").text.toString(), w.getValue("loc").text.toString()))
                    weatherResult.text = err ?: "Sent. See Logs."
                })
            }, 16)
            stack(weatherResult, 8)

            // Mock music: one button per state. The watch's controls show in Logs and act on the real player.
            val track = input("Track", "Test song")
            val artist = input("Artist", "Test artist")
            val musicResult = label(dim = true)
            stack(label("Debug: mock music", 26f, bold = true), 32)
            stack(label("Sent to the watch like a real player change.", dim = true), 4)
            stack(track, 16)
            stack(artist, 8)
            stack(horizontal().apply {
                listOf("PLAYING", "PAUSED", "STOPPED").forEach { state ->
                    share(textButton(state) {
                        val err = BleService.send(musicJson(state, track.text.toString(), artist.text.toString()))
                        musicResult.text = err ?: "Sent $state. See Logs."
                    })
                }
            }, 16)
            stack(musicResult, 8)

            // Mock navigation: pick any action to check each watch icon. End sends the empty line Maps' end does.
            val instr = input("Instruction", "High St towards Null St")
            val distance = input("Distance (m)", "966").apply { inputType = InputType.TYPE_CLASS_NUMBER }
            val eta = input("ETA (HH:MM)", "08:39")
            val action = Spinner(this@DebugActivity).apply {
                adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, NAV_ACTIONS)
            }
            val navResult = label(dim = true)
            stack(label("Debug: mock navigation", 26f, bold = true), 32)
            stack(label("Sent to the watch like a Google Maps step.", dim = true), 4)
            stack(instr, 16)
            stack(distance, 8)
            stack(eta, 8)
            stack(label("Action", dim = true), 16)
            stack(action)
            stack(horizontal().apply {
                share(textButton("End") {
                    navResult.text = BleService.send(JSONObject().put("type", "nav").toString()) ?: "Sent end. See Logs."
                })
                share(filledButton("Send") {
                    val err = BleService.send(navJson(instr.text.toString(), distance.text.toString().toIntOrNull() ?: 0,
                        NAV_ACTIONS[action.selectedItemPosition], eta.text.toString()))
                    navResult.text = err ?: "Sent. See Logs."
                })
            }, 16)
            stack(navResult, 8)
        }
        setContentView(ScrollView(this).apply { addView(column); padForSystemBars(extraDp = 20) })
    }
}
