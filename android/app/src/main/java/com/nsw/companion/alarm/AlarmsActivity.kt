package com.nsw.companion.alarm

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.text.InputFilter
import android.text.format.DateFormat
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.Toast
import com.nsw.companion.log.LogStore
import com.nsw.companion.ui.card
import com.nsw.companion.ui.filledButton
import com.nsw.companion.ui.horizontal
import com.nsw.companion.ui.label
import com.nsw.companion.ui.padForSystemBars
import com.nsw.companion.ui.share
import com.nsw.companion.ui.stack
import com.nsw.companion.ui.vertical

/** The alarm list. Every change is saved and pushed to the watch (Alarms.save). */
class AlarmsActivity : Activity() {

    private lateinit var rows: LinearLayout
    private var alarms = listOf<Alarm>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LogStore.init(this)
        rows = vertical()
        val column = vertical().apply {
            addView(horizontal().apply {
                share(label("Alarms", 26f, bold = true))
                addView(filledButton("Add") { edit(null) })
            })
            stack(label("The watch rings the alarms that are on, max $MAX_ON. Tap to edit, long-press to delete.", dim = true), 4)
            stack(rows, 12)
        }
        setContentView(ScrollView(this).apply { addView(column); padForSystemBars(extraDp = 20) })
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
        rows.removeAllViews()
        if (alarms.isEmpty()) rows.stack(label("No alarms. Tap Add.", dim = true))
        alarms.forEachIndexed { i, a -> rows.stack(row(i, a), 8) }
    }

    private fun row(i: Int, a: Alarm): View {
        val toggle = Switch(this).apply {
            isChecked = a.on
            setOnCheckedChangeListener { _, on ->
                if (on == a.on) return@setOnCheckedChangeListener // our own reset below
                if (on && full(alarms)) {
                    isChecked = false
                    return@setOnCheckedChangeListener toast("Max $MAX_ON alarms on. Turn one off first.")
                }
                update(alarms.replace(i, a.copy(on = on).armed(System.currentTimeMillis())))
            }
        }
        val sub = listOf(daysText(a.days), a.label).filter { it.isNotEmpty() }.joinToString("  ·  ")
        return vertical().apply {
            card(clickable = true)
            addView(horizontal().apply { share(label("%02d:%02d".format(a.h, a.m), 28f, bold = true)); addView(toggle) })
            addView(label(sub, dim = true))
            alpha = if (a.on) 1f else 0.6f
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

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun List<Alarm>.replace(i: Int, a: Alarm) = toMutableList().also { it[i] = a }
}
