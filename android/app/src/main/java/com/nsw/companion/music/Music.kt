package com.nsw.companion.music

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import com.nsw.companion.bluetooth.BleService
import com.nsw.companion.log.LogStore
import com.nsw.companion.notify.NotifyListener
import org.json.JSONObject

/** The JSON line sent to the watch. STOPPED always means no song: track and artist are sent empty. */
fun musicJson(state: String, track: String, artist: String): String {
    val stopped = state == "STOPPED"
    return JSONObject()
        .put("type", "music")
        .put("state", state)
        .put("track", if (stopped) "" else track.take(64))
        .put("artist", if (stopped) "" else artist.take(64))
        .toString()
}

/** Android PlaybackState.STATE_* as the watch's state. */
fun musicState(state: Int?): String = when (state) {
    PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING -> "PLAYING"
    PlaybackState.STATE_PAUSED -> "PAUSED"
    else -> "STOPPED"
}

/**
 * Phone media player -> watch (track, artist, state), and the watch's controls -> player.
 * Reading other apps' media sessions needs Notification access, so NotifyListener starts and stops this.
 * Main thread only.
 */
object Music {
    private var sessions: List<MediaController> = emptyList()
    /** The last line sent, resent when the watch reconnects. */
    private var last: String? = null

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = update()
        override fun onMetadataChanged(metadata: MediaMetadata?) = update()
    }
    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { watch(it.orEmpty()) }

    fun start(ctx: Context) {
        val msm = ctx.getSystemService(MediaSessionManager::class.java)
        val me = ComponentName(ctx, NotifyListener::class.java)
        msm.addOnActiveSessionsChangedListener(sessionsChanged, me)
        watch(msm.getActiveSessions(me))
    }

    fun stop(ctx: Context) {
        ctx.getSystemService(MediaSessionManager::class.java).removeOnActiveSessionsChangedListener(sessionsChanged)
        watch(emptyList())
    }

    fun resend() {
        BleService.send(last ?: return)
    }

    /** [act] from the watch: PLAY, PAUSE, NEXT, PREV, VOLUP, VOLDOWN. */
    fun onWatch(ctx: Context, act: String) {
        val c = current()
        val t = c?.transportControls
        when (act.uppercase()) {
            "PLAY" -> t?.play()
            "PAUSE" -> t?.pause()
            "NEXT" -> t?.skipToNext()
            "PREV" -> t?.skipToPrevious()
            "VOLUP", "VOLDOWN" -> {
                val dir = if (act.uppercase() == "VOLUP") AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                // The player's own volume (also right for Cast), else the phone's media volume.
                c?.adjustVolume(dir, 0)
                    ?: ctx.getSystemService(AudioManager::class.java).adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, 0)
                return
            }
            else -> return LogStore.phone("Unknown music command: $act")
        }
        if (t == null) LogStore.phone("Music $act: no player")
    }

    private fun watch(list: List<MediaController>) {
        sessions.forEach { it.unregisterCallback(callback) }
        sessions = list
        list.forEach { it.registerCallback(callback) }
        update()
    }

    /** The playing player, else the most recent one. */
    private fun current() =
        sessions.firstOrNull { musicState(it.playbackState?.state) == "PLAYING" } ?: sessions.firstOrNull()

    private fun update() {
        val c = current()
        val m = c?.metadata
        val artist = m?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: m?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        val json = musicJson(
            musicState(c?.playbackState?.state),
            m?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
            artist.orEmpty(),
        )
        if (json == last) return // playback position updates fire often and change nothing the watch shows
        last = json
        BleService.send(json)
    }
}
