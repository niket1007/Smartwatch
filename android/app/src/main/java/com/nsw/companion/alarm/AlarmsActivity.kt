package com.nsw.companion.alarm

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.text.InputFilter
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import com.nsw.companion.log.LogStore
import com.nsw.companion.ui.Orbit
import com.nsw.companion.ui.card
import com.nsw.companion.ui.dp
import com.nsw.companion.ui.figure
import com.nsw.companion.ui.filledButton
import com.nsw.companion.ui.glowCard
import com.nsw.companion.ui.horizontal
import com.nsw.companion.ui.label
import com.nsw.companion.ui.share
import com.nsw.companion.ui.stack
import com.nsw.companion.ui.tabScreen
import com.nsw.companion.ui.title
import com.nsw.companion.ui.toast
import com.nsw.companion.ui.vertical

/** The alarm list. Every change is saved and pushed to the watch (Alarms.save). */
class AlarmsActivity : Activity() {

    private lateinit var rows: LinearLayout
    private lateinit var nextCard: LinearLayout
    private lateinit var nextTime: TextView
    private lateinit var nextWhen: TextView
    private var alarms = listOf<Alarm>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LogStore.init(this)
        rows = vertical()
        nextTime = figure(sizeSp = 44f)
        nextWhen = label(sizeSp = 13f).apply { setTextColor(Orbit.INK_SOFT) }
        nextCard = vertical().apply {
            glowCard()
            addView(label("Next alarm", 13f, bold = true).apply { setTextColor(Orbit.ACCENT) })
            stack(nextTime, 6)
            stack(nextWhen, 6)
        }
        val add = filledButton("+") { edit(null) }.apply {
            textSize = 24f
            contentDescription = "Add alarm"
            setPadding(0, 0, 0, 0)
        }
        val content = vertical().apply {
            addView(horizontal().apply {
                share(title("Alarms"))
                addView(add, LinearLayout.LayoutParams(dp(48), dp(48)))
            })
            stack(label("The watch rings the alarms that are on (max $MAX_ON).", dim = true), 6)
            stack(nextCard, 18)
            stack(rows, 6)
            stack(label("Tap to edit · long-press to delete", 12f, dim = true).apply { gravity = Gravity.CENTER }, 14)
        }
        tabScreen(content, AlarmsActivity::class.java)
    }

    override fun onStart() {
        super.onStart()
        alarms = Alarms.load(this) // once alarms that rang while away show as off
        show()
    }

    private fun update(list: List<Alarm>) {
        alarms = list
        Alarms.save(this, list)
        show()
    }

    private fun show() {
        val now = System.currentTimeMillis()
        val next = nextAlarm(alarms, now)
        nextCard.visibility = if (next == null) View.GONE else View.VISIBLE
        if (next != null) {
            val (a, at) = next
            nextTime.text = "%02d:%02d".format(a.h, a.m)
            nextWhen.text = "${dayName(at)} · in ${untilText(at - now)}"
        }

        rows.removeAllViews()
        if (alarms.isEmpty()) rows.stack(label("No alarms yet. Tap + to add one.", dim = true), 12)
        alarms.forEachIndexed { i, a -> rows.stack(row(i, a), 12) }
    }

    private fun dayName(at: Long) = when {
        DateUtils.isToday(at) -> "Today"
        DateUtils.isToday(at - DateUtils.DAY_IN_MILLIS) -> "Tomorrow"
        else -> DateFormat.format("EEEE", at).toString()
    }

    private fun untilText(ms: Long): String {
        val mins = (ms + 59_999) / 60_000
        val d = mins / 1440
        val h = mins % 1440 / 60
        val m = mins % 60
        return when {
            d > 0 -> "$d d $h h"
            h > 0 -> "$h h $m m"
            else -> "$m m"
        }
    }

    private fun row(i: Int, a: Alarm): View {
        val toggle = Switch(this).apply {
            isChecked = a.on
            contentDescription = "Alarm %02d:%02d".format(a.h, a.m)
            setOnCheckedChangeListener { _, on ->
                if (on == a.on) return@setOnCheckedChangeListener // our own reset below
                if (on && full(alarms)) {
                    isChecked = false
                    return@setOnCheckedChangeListener toast("Max $MAX_ON alarms on. Turn one off first.")
                }
                update(alarms.replace(i, a.copy(on = on).armed(System.currentTimeMillis())))
            }
        }
        val sub = listOf(a.label, daysText(a.days)).filter { it.isNotEmpty() }.joinToString(" · ")
        return horizontal().apply {
            card(clickable = true, dim = !a.on)
            share(vertical().apply {
                addView(figure("%02d:%02d".format(a.h, a.m)).apply { if (!a.on) setTextColor(Orbit.MUTED) })
                stack(label(sub, 13f).apply { setTextColor(if (a.on) Orbit.INK_SOFT else Orbit.DIM) }, 6)
            })
            addView(toggle)
            setOnClickListener { edit(i) }
            setOnLongClickListener {
                AlertDialog.Builder(this@AlarmsActivity)
                    .setMessage("Delete the %02d:%02d alarm?".format(a.h, a.m))
                    .setPositiveButton("Delete") { _, _ -> update(alarms.filterIndexed { j, _ -> j != i }) }
                    .setNegativeButton("Cancel", null)
                    .show()
                true
            }
        }
    }

    /** Time picker, then days + label. [i] null = new alarm. */
    private fun edit(i: Int?) {
        val old = i?.let { alarms[it] } ?: Alarm(7, 0)
        TimePickerDialog(this, { _, h, m -> details(i, old.copy(h = h, m = m)) }, old.h, old.m, DateFormat.is24HourFormat(this)).show()
    }

    private fun details(i: Int?, a: Alarm) {
        val names = arrayOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        val checked = BooleanArray(7) { a.days and (1 shl it) != 0 }
        val labelInput = EditText(this).apply {
            hint = "Label (optional)"
            setText(a.label)
            isSingleLine = true
            filters = arrayOf(InputFilter.LengthFilter(20))
        }
        AlertDialog.Builder(this)
            .setTitle("Repeat (none = once)")
            .setMultiChoiceItems(names, checked) { _, d, on -> checked[d] = on }
            .setView(LinearLayout(this).apply { setPadding(60, 0, 60, 0); addView(labelInput, LinearLayout.LayoutParams(-1, -2)) })
            .setPositiveButton("Save") { _, _ ->
                val days = checked.foldIndexed(0) { d, acc, on -> if (on) acc or (1 shl d) else acc }
                var b = a.copy(days = days, label = labelInput.text.toString().trim())
                if (i == null) {
                    // A new alarm starts on, unless 5 are already on.
                    b = b.copy(on = !full(alarms))
                    if (!b.on) toast("Saved off: max $MAX_ON alarms on.")
                }
                b = b.armed(System.currentTimeMillis())
                update(if (i == null) alarms + b else alarms.replace(i, b))
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun List<Alarm>.replace(i: Int, a: Alarm) = toMutableList().also { it[i] = a }
}
