package com.nsw.companion.log

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.nsw.companion.ui.accentColor
import com.nsw.companion.ui.card
import com.nsw.companion.ui.dp
import com.nsw.companion.ui.horizontal
import com.nsw.companion.ui.label
import com.nsw.companion.ui.padForSystemBars
import com.nsw.companion.ui.rounded
import com.nsw.companion.ui.share
import com.nsw.companion.ui.stack
import com.nsw.companion.ui.textButton
import com.nsw.companion.ui.textColor
import com.nsw.companion.ui.themeColor
import com.nsw.companion.ui.vertical

/** Two views of the BLE log: what came from the watch, and what the phone sent. */
class LogActivity : Activity() {
    private var showWatch = true
    private lateinit var watchTab: TextView
    private lateinit var phoneTab: TextView
    private lateinit var countView: TextView
    private lateinit var logView: TextView
    private lateinit var scroll: ScrollView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LogStore.init(this) // Android can restore this screen directly after killing the app

        watchTab = tab("From watch", watch = true)
        phoneTab = tab("Sent by phone", watch = false)
        countView = label(sizeSp = 12f, dim = true)
        logView = label(sizeSp = 11f).apply {
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        scroll = ScrollView(this).apply {
            card()
            addView(logView)
        }

        val header = horizontal().apply {
            share(label("Logs", 26f, bold = true))
            addView(textButton("Clear") { LogStore.clear(showWatch) })
        }
        val tabs = horizontal().apply {
            card()
            val p = dp(4)
            setPadding(p, p, p, p)
            share(watchTab)
            share(phoneTab)
        }

        val root = vertical().apply {
            stack(header)
            stack(tabs, 12)
            stack(countView, 12)
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(6) })
        }
        root.padForSystemBars(extraDp = 20)
        setContentView(root)
    }

    override fun onStart() {
        super.onStart()
        LogStore.onChange = ::render
        render()
    }

    override fun onStop() {
        LogStore.onChange = null
        super.onStop()
    }

    private fun tab(text: String, watch: Boolean) = label(text, 15f, bold = true).apply {
        gravity = Gravity.CENTER
        setPadding(0, dp(10), 0, dp(10))
        setOnClickListener { showWatch = watch; render() }
    }

    private fun styleTab(tab: TextView, selected: Boolean) {
        tab.background = if (selected) rounded(accentColor(), 12) else null
        tab.setTextColor(if (selected) themeColor(android.R.attr.textColorPrimaryInverse) else textColor())
    }

    private fun render() {
        val lines = if (showWatch) LogStore.fromWatch else LogStore.fromPhone
        logView.text = if (lines.isEmpty()) "Nothing yet." else lines.joinToString("\n")
        countView.text = "Newest ${lines.size} lines · full history in ble_log.txt (max 10 MB)"
        styleTab(watchTab, showWatch)
        styleTab(phoneTab, !showWatch)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }
}
