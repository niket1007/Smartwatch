package com.nsw.companion

import android.media.session.PlaybackState
import com.nsw.companion.music.musicJson
import com.nsw.companion.music.musicState
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class MusicTest {
    @Test fun musicJsonFields() {
        val j = JSONObject(musicJson("PLAYING", "Song", "x".repeat(100)))
        assertEquals("music", j.getString("type"))
        assertEquals("PLAYING", j.getString("state"))
        assertEquals("Song", j.getString("track"))
        assertEquals(64, j.getString("artist").length)
    }

    @Test fun stoppedHasNoSong() {
        val j = JSONObject(musicJson("STOPPED", "Song", "Band"))
        assertEquals("", j.getString("track"))
        assertEquals("", j.getString("artist"))
    }

    @Test fun playbackStateToWatchState() {
        assertEquals("PLAYING", musicState(PlaybackState.STATE_PLAYING))
        assertEquals("PLAYING", musicState(PlaybackState.STATE_BUFFERING))
        assertEquals("PAUSED", musicState(PlaybackState.STATE_PAUSED))
        assertEquals("STOPPED", musicState(PlaybackState.STATE_STOPPED))
        assertEquals("STOPPED", musicState(null))
    }
}
