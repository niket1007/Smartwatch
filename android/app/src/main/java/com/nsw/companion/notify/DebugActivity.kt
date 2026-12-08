package com.nsw.companion.notify

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import com.nsw.companion.bluetooth.BleService
import com.nsw.companion.log.LogStore
import com.nsw.companion.ui.filledButton
import com.nsw.companion.ui.label
import com.nsw.companion.ui.padForSystemBars
import com.nsw.companion.ui.stack
import com.nsw.companion.ui.vertical
import android.widget.ScrollView

/** Send a made-up app notification to the watch, through the same path as real ones. */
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
        }
        setContentView(ScrollView(this).apply { addView(column); padForSystemBars(extraDp = 20) })
    }
}
