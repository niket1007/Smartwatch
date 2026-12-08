package com.nsw.companion.log

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors

/**
 * BLE traffic log, split by direction.
 *
 * Every line goes to one file, filesDir/ble_log.txt, tagged "W " (from watch) or "P " (sent by phone).
 * The file is capped at 10 MB: when it grows past that, the oldest lines are dropped down to 8 MB
 * (dropping a margin, not one line, so the 10 MB rewrite happens rarely).
 * The screen shows the newest 500 lines per side, loaded from the file at startup.
 *
 * Memory buffers are main-thread only; file work runs on one background thread, in order.
 */
object LogStore {
    private const val SCREEN_LINES = 500
    private const val MAX_FILE_BYTES = 10L * 1024 * 1024
    private const val TRIM_TO_BYTES = 8 * 1024 * 1024
    private const val WATCH_TAG = "W "
    private const val PHONE_TAG = "P "
    private val TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")

    val fromWatch = ArrayDeque<String>()
    val fromPhone = ArrayDeque<String>()

    /** Set by the visible log screen; called after every change. */
    var onChange: (() -> Unit)? = null

    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var file: File? = null

    /** Open the log file and load its newest lines onto the screen. Safe to call more than once. */
    fun init(context: Context) {
        if (file != null) return
        val f = File(context.filesDir, "ble_log.txt")
        file = f
        io.execute {
            val lines = try { if (f.exists()) f.readLines() else emptyList() } catch (e: IOException) { emptyList() }
            val watch = lines.tail(WATCH_TAG)
            val phone = lines.tail(PHONE_TAG)
            main.post {
                // Lines logged while we were reading are newer, so the file's lines go in front.
                fromWatch.addAll(0, watch); fromWatch.trimTo(SCREEN_LINES)
                fromPhone.addAll(0, phone); fromPhone.trimTo(SCREEN_LINES)
                onChange?.invoke()
            }
        }
    }

    fun watch(text: String) = add(WATCH_TAG, fromWatch, text)
    fun phone(text: String) = add(PHONE_TAG, fromPhone, text)

    /** Clear one side, on screen and in the file. */
    fun clear(watchSide: Boolean) {
        val tag = if (watchSide) WATCH_TAG else PHONE_TAG
        (if (watchSide) fromWatch else fromPhone).clear()
        onChange?.invoke()
        val f = file ?: return
        io.execute {
            safely { replace(f, f.readLines().filterNot { it.startsWith(tag) }.joinToString("") { "$it\n" }.toByteArray()) }
        }
    }

    private fun add(tag: String, lines: ArrayDeque<String>, text: String) {
        // One entry = one file line, so newlines inside received data are shown as ⏎.
        val entry = "${LocalDateTime.now().format(TIME)}  ${text.replace("\r", "").replace("\n", " ⏎ ")}"
        lines.addLast(entry)
        lines.trimTo(SCREEN_LINES)
        onChange?.invoke()

        val f = file ?: return
        io.execute {
            safely {
                f.appendText("$tag$entry\n")
                if (f.length() > MAX_FILE_BYTES) replace(f, dropOldest(f.readBytes(), TRIM_TO_BYTES))
            }
        }
    }

    /** Write to a temp file then rename, so a crash mid-write never leaves a half-written log. */
    private fun replace(f: File, bytes: ByteArray) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(f)) throw IOException("rename failed")
    }

    // Logging must never crash the app: a failed write only loses that log line.
    private inline fun safely(block: () -> Unit) {
        try { block() } catch (e: IOException) { android.util.Log.w("LogStore", "log file write failed", e) }
    }

    private fun List<String>.tail(tag: String) =
        asSequence().filter { it.startsWith(tag) }.map { it.substring(tag.length) }.toList().takeLast(SCREEN_LINES)

    private fun ArrayDeque<String>.trimTo(max: Int) {
        while (size > max) removeFirst()
    }
}

/**
 * Keep at most [keepBytes] of the newest data, cut at a line start so no line is half-kept.
 * Top-level (not in LogStore) so a plain JVM unit test can call it without Android classes.
 */
internal fun dropOldest(data: ByteArray, keepBytes: Int): ByteArray {
    if (data.size <= keepBytes) return data
    var start = data.size - keepBytes
    if (data[start - 1] != '\n'.code.toByte()) {
        while (start < data.size && data[start] != '\n'.code.toByte()) start++
        start++ // skip the newline itself
    }
    return if (start >= data.size) ByteArray(0) else data.copyOfRange(start, data.size)
}
