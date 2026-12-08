package com.nsw.companion.notify

import android.app.Activity
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.Process
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import com.nsw.companion.ui.card
import com.nsw.companion.ui.horizontal
import com.nsw.companion.ui.label
import com.nsw.companion.ui.padForSystemBars
import com.nsw.companion.ui.share
import com.nsw.companion.ui.stack
import com.nsw.companion.ui.vertical

/** Choose which apps' notifications go to the watch, and each app's group. Work apps first, then the rest. */
class AppsActivity : Activity() {

    /** [key] is "package#profile", see NotifySettings.appKey. */
    private class App(val key: String, val name: String, val work: Boolean)

    private lateinit var list: LinearLayout
    private lateinit var apps: List<App>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // LauncherApps lists every profile (personal + work).
        val launcherApps = getSystemService(LauncherApps::class.java)
        apps = launcherApps.profiles.flatMap { user ->
            val work = user != Process.myUserHandle()
            launcherApps.getActivityList(null, user)
                .filter { it.applicationInfo.packageName != packageName }
                .map { App(NotifySettings.appKey(this, it.applicationInfo.packageName, user), it.label.toString(), work) }
        }.distinctBy { it.key }.sortedBy { it.name.lowercase() }

        val search = EditText(this).apply {
            hint = "Search apps"
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) = show(s.toString())
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        list = vertical()

        val column = vertical().apply {
            stack(label("Apps", 26f, bold = true))
            stack(label("Switch on the apps whose notifications go to the watch.", dim = true), 4)
            stack(search, 12)
            stack(list, 8)
        }
        setContentView(ScrollView(this).apply { addView(column); padForSystemBars(extraDp = 20) })
        show("")
    }

    /** Rebuild the two sections with the apps whose name contains [query]. State lives in NotifySettings, so rebuilding loses nothing. */
    private fun show(query: String) {
        list.removeAllViews()
        val shown = apps.filter { it.name.contains(query.trim(), ignoreCase = true) }
        for ((title, group) in listOf("Work" to shown.filter { it.work }, "Other" to shown.filter { !it.work })) {
            if (group.isEmpty()) continue
            list.stack(label(title, 17f, bold = true), if (list.childCount == 0) 0 else 20)
            group.forEach { list.stack(row(it), 8) }
        }
        if (list.childCount == 0) list.stack(label("No apps match.", dim = true))
    }

    private fun row(app: App): View {
        val spinner = groupSpinner(NotifySettings.group(this, app.key)) { NotifySettings.setGroup(this, app.key, it) }
        val enabled = NotifySettings.isEnabled(this, app.key)
        spinner.visibility = if (enabled) View.VISIBLE else View.GONE
        val toggle = Switch(this).apply {
            isChecked = enabled
            setOnCheckedChangeListener { _, on ->
                NotifySettings.setEnabled(this@AppsActivity, app.key, on)
                spinner.visibility = if (on) View.VISIBLE else View.GONE
            }
        }
        return vertical().apply {
            card()
            addView(horizontal().apply { share(label(app.name, 16f)); addView(toggle) })
            stack(spinner, 4)
        }
    }
}
