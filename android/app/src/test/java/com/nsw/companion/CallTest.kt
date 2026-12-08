package com.nsw.companion

import com.nsw.companion.bluetooth.LineBuffer
import com.nsw.companion.call.callStatus
import com.nsw.companion.call.callJson
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class CallTest {
    private val idle = "IDLE"
    private val ringing = "RINGING"
    private val offhook = "OFFHOOK"

    @Test fun callJsonFields() {
        val j = JSONObject(callJson("INCOMING", "+491234", "Alice"))
        assertEquals("call", j.getString("type"))
        assertEquals("INCOMING", j.getString("status"))
        assertEquals("+491234", j.getString("number"))
        assertEquals("Alice", j.getString("name"))
    }

    @Test fun stateChangesToStatus() {
        assertEquals("INCOMING", callStatus(idle, ringing))
        assertEquals("ACCEPT", callStatus(ringing, offhook))
        assertEquals("OUTGOING", callStatus(idle, offhook))
        assertEquals("END", callStatus(ringing, idle))
        assertEquals("END", callStatus(offhook, idle))
        assertEquals("INCOMING", callStatus(offhook, ringing)) // call waiting
        assertEquals(null, callStatus(ringing, ringing))
    }

    @Test fun linesJoinAcrossChunksAndUtf8Splits() {
        val bytes = "{\"a\":\"é\"}\r\n{\"type\":\"call\",\"act\":\"ACCEPT\"}\npart".toByteArray()
        val lb = LineBuffer()
        // Split inside the 2-byte "é" and inside the second line.
        val split = bytes.indexOf(0xC3.toByte()) + 1
        val out = lb.feed(bytes.copyOfRange(0, split)) + lb.feed(bytes.copyOfRange(split, 20)) +
            lb.feed(bytes.copyOfRange(20, bytes.size))
        assertEquals(listOf("{\"a\":\"é\"}", "{\"type\":\"call\",\"act\":\"ACCEPT\"}"), out)
        assertEquals(listOf("partx"), lb.feed("x\n".toByteArray()))
    }
}
