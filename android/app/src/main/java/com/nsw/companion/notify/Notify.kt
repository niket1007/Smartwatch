package com.nsw.companion.notify

import android.content.Context
import android.os.UserHandle
import android.os.UserManager
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import org.json.JSONObject

/** Same list as the watch firmware. The watch treats anything else as Others. */
object Groups {
    val ALL = listOf("Office", "Messages", "Calls", "Others")
    const val DEFAULT = "Others"
}

// ponytail: limits are guesses until the firmware buffer size is known; only these three constants change.
private const val SRC_MAX = 32
private const val TITLE_MAX = 64
private const val BODY_MAX = 200

/** The JSON line sent to the watch (without the trailing newline, BleConnection adds it). */
fun notifyJson(id: Int, src: String, title: String, body: String, group: String): String =
    JSONObject()
        .put("type", "notify")
        .put("id", id)
        .put("src", src.take(SRC_MAX))
        .put("title", title.take(TITLE_MAX))
        .put("body", body.take(BODY_MAX))
        .put("group_name", if (group in Groups.ALL) group else Groups.DEFAULT)
        .toString()

/** Which apps are forwarded, and the group of each. Saved in SharedPreferences. Keys are "package#profile". */
object NotifySettings {
    /** The same package in the personal and work profile gets two different keys. */
    fun appKey(ctx: Context, pkg: String, user: UserHandle) =
        "$pkg#${ctx.getSystemService(UserManager::class.java).getSerialNumberForUser(user)}"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("notify", Context.MODE_PRIVATE)

    fun isEnabled(ctx: Context, pkg: String) = pkg in prefs(ctx).getStringSet("enabled", emptySet())!!

    fun setEnabled(ctx: Context, pkg: String, on: Boolean) {
        val set = HashSet(prefs(ctx).getStringSet("enabled", emptySet())!!)
        if (on) set.add(pkg) else set.remove(pkg)
        prefs(ctx).edit().putStringSet("enabled", set).apply()
    }

    fun group(ctx: Context, pkg: String) = prefs(ctx).getString("group_$pkg", Groups.DEFAULT)!!

    fun setGroup(ctx: Context, pkg: String, group: String) =
        prefs(ctx).edit().putString("group_$pkg", group).apply()
}

fun Context.groupSpinner(selected: String, onPick: (String) -> Unit = {}) = Spinner(this).apply {
    adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, Groups.ALL)
    setSelection(Groups.ALL.indexOf(selected).coerceAtLeast(0))
    onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) = onPick(Groups.ALL[pos])
        override fun onNothingSelected(p: AdapterView<*>?) {}
    }
}
