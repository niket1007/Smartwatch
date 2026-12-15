package com.nsw.companion.battery

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.Bundle
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.nsw.companion.log.LogStore
import com.nsw.companion.ui.MEDIUM
import com.nsw.companion.ui.Orbit
import com.nsw.companion.ui.card
import com.nsw.companion.ui.dp
import com.nsw.companion.ui.figure
import com.nsw.companion.ui.horizontal
import com.nsw.companion.ui.label
import com.nsw.companion.ui.rounded
import com.nsw.companion.ui.share
import com.nsw.companion.ui.stack
import com.nsw.companion.ui.tabScreen
import com.nsw.companion.ui.textButton
import com.nsw.companion.ui.title
import com.nsw.companion.ui.vertical
import kotlin.math.roundToInt

/** Watch battery % over time, for the picked range. Tinted bands = charging. */
class BatteryActivity : Activity() {
    private val ranges = listOf("24 h" to 1, "7 days" to 7, "30 days" to 30)
    private var days = 7

    private lateinit var nowView: TextView
    private lateinit var stateView: TextView
    private lateinit var updatedView: TextView
    private lateinit var chips: LinearLayout
    private lateinit var graph: BatteryGraph
    private lateinit var drainView: TextView
    private lateinit var leftView: TextView
    private lateinit var chargeView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LogStore.init(this)
        Battery.init(this)
        nowView = figure(sizeSp = 64f)
        stateView = label(sizeSp = 13f, bold = true).apply { setTextColor(Orbit.ACCENT) }
        updatedView = label(sizeSp = 13f, dim = true)
        chips = horizontal()
        graph = BatteryGraph(this).apply { card() }
        drainView = figure(sizeSp = 20f)
        leftView = figure(sizeSp = 20f)
        chargeView = figure(sizeSp = 20f)

        val content = vertical().apply {
            addView(horizontal().apply {
                share(title("Battery"))
                addView(textButton("Clear history") {
                    AlertDialog.Builder(this@BatteryActivity)
                        .setMessage("Clear the battery history?")
                        .setPositiveButton("Clear") { _, _ -> Battery.clear() }
                        .setNegativeButton("Cancel", null)
                        .show()
                })
            })
            stack(horizontal().apply {
                gravity = Gravity.BOTTOM
                addView(nowView)
                addView(vertical().apply {
                    setPadding(dp(14), 0, 0, dp(6))
                    addView(stateView)
                    stack(updatedView, 2)
                })
            }, 16)
            stack(chips, 18)
            addView(graph, LinearLayout.LayoutParams(-1, dp(250)).apply { topMargin = dp(14) })
            stack(horizontal().apply {
                share(stat("Drain", drainView))
                share(stat("Time left", leftView), 10)
                share(stat("Last charge", chargeView), 10)
            }, 14)
        }
        tabScreen(content, BatteryActivity::class.java)
    }

    private fun stat(name: String, value: TextView) = vertical().apply {
        card()
        addView(label(name, 12f, dim = true))
        stack(value, 6)
    }

    override fun onStart() {
        super.onStart()
        Battery.onChange = ::render
        render()
    }

    override fun onStop() {
        if (Battery.onChange == ::render) Battery.onChange = null // the next tab may have set its own already
        super.onStop()
    }

    private fun render() {
        val since = System.currentTimeMillis() - days * 86_400_000L
        val shown = Battery.samples.filter { it.at >= since }
        graph.samples = shown
        graph.invalidate()

        val last = Battery.samples.lastOrNull()
        nowView.text = last?.let { "${it.bat}%" } ?: "--"
        stateView.text = when {
            last == null -> "No readings yet"
            last.chg -> "Charging"
            else -> "Discharging"
        }
        updatedView.text = last?.let { "Updated ${DateUtils.getRelativeTimeSpanString(it.at)}" }
            ?: "The watch sends them while connected."

        val drain = drainPerDay(shown)
        drainView.text = drain?.let { "${it.roundToInt()}%/day" } ?: "--"
        leftView.text = if (drain == null || last == null || last.chg) "--" else formatLeft(last.bat / drain)
        chargeView.text = Battery.samples.lastOrNull { it.chg }?.let { DateFormat.format("EEE", it.at).toString() } ?: "--"

        chips.removeAllViews()
        ranges.forEachIndexed { i, (name, d) ->
            val on = d == days
            chips.addView(label(name, 13f, bold = on).apply {
                gravity = Gravity.CENTER
                minHeight = dp(36)
                setPadding(dp(14), 0, dp(14), 0)
                setTextColor(if (on) Orbit.BG else Orbit.INK_SOFT)
                background = rounded(if (on) Orbit.ACCENT else 0, 18, if (on) null else Orbit.LINE)
                isSelected = on
                setOnClickListener { days = d; render() }
            }, LinearLayout.LayoutParams(-2, -2).apply { if (i > 0) marginStart = dp(8) })
        }
    }

    private fun formatLeft(daysLeft: Double) =
        if (daysLeft >= 1) "~${daysLeft.roundToInt()} d" else "~${(daysLeft * 24).roundToInt()} h"
}

private class BatteryGraph(ctx: Context) : View(ctx) {
    var samples: List<Sample> = emptyList()

    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Orbit.MUTED; textSize = ctx.dp(11).toFloat() }
    private val grid = Paint().apply { color = Orbit.LINE_DIM; strokeWidth = 1f }
    private val charging = Paint().apply { color = Orbit.tint(Orbit.ACCENT, 0x14) }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Orbit.ACCENT; style = Paint.Style.STROKE; strokeWidth = ctx.dp(2).toFloat() + 0.5f
        strokeJoin = Paint.Join.ROUND
    }
    private val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Orbit.BG }
    private val tipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Orbit.INK }
    private val tipText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Orbit.BG; textSize = ctx.dp(12).toFloat(); typeface = MEDIUM
    }

    /** The tapped reading; null after Clear or when it has been dropped. */
    private var picked: Sample? = null
    private var plotLeft = 0f
    private var plotRight = 0f

    /** Tap or drag picks the reading nearest in time to the finger. */
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val s = samples
        if (s.isEmpty()) return false
        if (e.action == MotionEvent.ACTION_DOWN || e.action == MotionEvent.ACTION_MOVE) {
            parent.requestDisallowInterceptTouchEvent(true)
            val t0 = s.first().at
            val span = (s.last().at - t0).coerceAtLeast(1)
            val at = t0 + ((e.x - plotLeft) / (plotRight - plotLeft) * span).toLong()
            picked = s.minBy { kotlin.math.abs(it.at - at) }
            invalidate()
        }
        if (e.action == MotionEvent.ACTION_UP) performClick()
        return true
    }

    override fun performClick() = super.performClick()

    override fun onDraw(c: Canvas) {
        val s = samples
        val left = paddingLeft + text.measureText("100%") + context.dp(8)
        val top = paddingTop + text.textSize / 2
        val right = (width - paddingRight).toFloat()
        val bottom = height - paddingBottom - text.textSize * 2
        plotLeft = left
        plotRight = right
        fun y(bat: Int) = bottom - (bottom - top) * bat / 100f

        for (pct in 0..100 step 50) {
            c.drawLine(left, y(pct), right, y(pct), grid)
            c.drawText("$pct%", paddingLeft.toFloat(), y(pct) + text.textSize / 3, text)
        }
        if (s.isEmpty()) {
            c.drawText("No readings in this range", left + context.dp(8), y(50) - context.dp(8), text)
            return
        }

        val t0 = s.first().at
        val span = (s.last().at - t0).coerceAtLeast(1)
        fun x(at: Long) = left + (right - left) * (at - t0) / span

        // A sample's charging flag holds until the next sample.
        for (i in 0 until s.size - 1) if (s[i].chg) c.drawRect(x(s[i].at), top, x(s[i + 1].at), bottom, charging)

        if (s.size > 1) {
            val p = Path().apply { moveTo(x(s[0].at), y(s[0].bat)); s.drop(1).forEach { lineTo(x(it.at), y(it.bat)) } }
            fill.shader = LinearGradient(0f, top, 0f, bottom, Orbit.tint(Orbit.ACCENT, 0x59), 0, Shader.TileMode.CLAMP)
            c.drawPath(Path(p).apply { lineTo(x(s.last().at), bottom); lineTo(x(t0), bottom); close() }, fill)
            c.drawPath(p, line)
        }
        // The latest reading: a ringed dot.
        val end = s.last()
        c.drawCircle(x(end.at), y(end.bat), line.strokeWidth * 2.2f, dotFill)
        c.drawCircle(x(end.at), y(end.bat), line.strokeWidth * 2.2f, line)

        val fmt = if (span > 24 * 3600_000L) "EEE d MMM" else "HH:mm"
        val first = DateFormat.format(fmt, t0).toString()
        val last = DateFormat.format(fmt, end.at).toString()
        val ty = bottom + text.textSize * 1.7f
        c.drawText(first, left, ty, text)
        c.drawText(last, right - text.measureText(last), ty, text)

        val p = picked?.takeIf { it in s } ?: return
        val px = x(p.at)
        val py = y(p.bat)
        c.drawLine(px, top, px, bottom, grid)
        c.drawCircle(px, py, line.strokeWidth * 2.5f, line)
        val tip = "${p.bat}%${if (p.chg) " · charging" else ""} · ${DateFormat.format("d MMM HH:mm", p.at)}"
        val pad = context.dp(7).toFloat()
        val w = tipText.measureText(tip) + pad * 2
        val h = tipText.textSize + pad * 2
        val tx = (px - w / 2).coerceIn(left, right - w)
        val tyTop = if (py - h - pad > top) py - h - pad else py + pad // above the dot, or below near the top
        c.drawRoundRect(tx, tyTop, tx + w, tyTop + h, pad, pad, tipBg)
        c.drawText(tip, tx + pad, tyTop + pad + tipText.textSize * 0.85f, tipText)
    }
}
