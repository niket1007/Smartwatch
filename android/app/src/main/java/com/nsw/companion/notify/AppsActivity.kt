package com.nsw.companion.notify

import android.app.Activity
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import com.nsw.companion.ui.MEDIUM
import com.nsw.companion.ui.Orbit
import com.nsw.companion.ui.boxed
import com.nsw.companion.ui.dp
import com.nsw.companion.ui.filledButton
import com.nsw.companion.ui.glowCard
import com.nsw.companion.ui.horizontal
import com.nsw.companion.ui.label
import com.nsw.companion.ui.rounded
import com.nsw.companion.ui.section
import com.nsw.companion.ui.share
import com.nsw.companion.ui.stack
import com.nsw.companion.ui.tabScreen
import com.nsw.companion.ui.textButton
import com.nsw.companion.ui.title
import com.nsw.companion.ui.vertical

/** Notification access, and which apps' notifications go to the watch (and each app's group). */
class AppsActivity : Activity() {

    /** [key] is "package#profile", see NotifySettings.appKey. */
    private class App(val key: String, val name: String, val work: Boolean)

    private val avatarColors = listOf(Orbit.ACCENT, 0xFF7AA8FF.toInt(), Orbit.WARN, 0xFFC69BFF.toInt())

    private lateinit var access: LinearLayout
    private lateinit var list: LinearLayout
    private lateinit var search: EditText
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

        search = EditText(this).boxed().apply {
            hint = "Search apps"
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) = show()
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        access = horizontal()
        list = vertical()

        val content = vertical().apply {
            addView(title("Notifications"))
            stack(label("Choose which apps buzz your wrist.", dim = true), 6)
            stack(access, 16)
            stack(search, 14)
            stack(list, 6)
        }
        tabScreen(content, AppsActivity::class.java)
    }

    override fun onStart() {
        super.onStart()
        showAccess()
        show()
    }

    private fun showAccess() {
        val granted = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(packageName) == true
        access.removeAllViews()
        access.glowCard(if (granted) Orbit.ACCENT else Orbit.WARN)
        access.setPadding(dp(14), dp(8), dp(8), dp(8))
        access.share(label(if (granted) "Notification access granted" else "Notification access is off", 13f).apply {
            setTextColor(if (granted) 0xFFCFD5DF.toInt() else Orbit.WARN)
        })
        access.addView(
            if (granted) textButton("Send test") { startActivity(Intent(this, DebugActivity::class.java)) }
            else filledButton("Allow") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        )
    }

    /** Rebuild the two groups from the apps matching the search. State lives in NotifySettings, so rebuilding loses nothing. */
    private fun show() {
        list.removeAllViews()
        val shown = apps.filter { it.name.contains(search.text.toString().trim(), ignoreCase = true) }
        val (on, off) = shown.partition { NotifySettings.isEnabled(this, it.key) }
        for ((name, group) in listOf("Sending to watch · ${on.size}" to on, "Other apps" to off)) {
            if (group.isEmpty()) continue
            list.stack(section(name, accent = group === on), 18)
            list.stack(vertical().apply {
                val enabled = group === on
                background = rounded(if (enabled) Orbit.SURFACE else Orbit.SURFACE_DIM, 20, if (enabled) Orbit.LINE else Orbit.LINE_DIM)
                group.forEachIndexed { i, app ->
                    if (i > 0) addView(View(context).apply { setBackgroundColor(Orbit.LINE_DIM) }, LinearLayout.LayoutParams(-1, 1))
                    stack(row(app))
                }
            }, 8)
        }
        if (list.childCount == 0) list.stack(label("No apps match.", dim = true), 18)
    }

    /** Toggling doesn't move the row, so it stays under the finger; it regroups on the next search or visit. */
    private fun row(app: App): View {
        val spinner = groupSpinner(NotifySettings.group(this, app.key)) { NotifySettings.setGroup(this, app.key, it) }
        val enabled = NotifySettings.isEnabled(this, app.key)
        spinner.visibility = if (enabled) View.VISIBLE else View.GONE
        val toggle = Switch(this).apply {
            isChecked = enabled
            contentDescription = app.name
            setOnCheckedChangeListener { _, on ->
                NotifySettings.setEnabled(this@AppsActivity, app.key, on)
                spinner.visibility = if (on) View.VISIBLE else View.GONE
            }
        }
        val color = avatarColors[(app.name.hashCode() and 0x7FFFFFFF) % avatarColors.size]
        val avatar = label(app.name.take(1).uppercase(), 15f).apply {
            typeface = MEDIUM
            gravity = Gravity.CENTER
            setTextColor(color)
            background = rounded(Orbit.tint(color, 0x26), 11)
        }
        return vertical().apply {
            setPadding(dp(14), dp(10), dp(14), dp(10))
            addView(horizontal().apply {
                addView(avatar, LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(12) })
                share(vertical().apply {
                    addView(label(app.name, 15f))
                    if (app.work) addView(label("Work profile", 12f, dim = true))
                })
                addView(toggle)
            })
            addView(spinner, LinearLayout.LayoutParams(-1, -2).apply { marginStart = dp(48); topMargin = dp(4) })
        }
    }
}
