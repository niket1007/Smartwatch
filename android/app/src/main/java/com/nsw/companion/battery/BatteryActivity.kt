package com.nsw.companion.battery

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.text.format.DateFormat
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.nsw.companion.log.LogStore
import com.nsw.companion.ui.accentColor
import com.nsw.companion.ui.card
import com.nsw.companion.ui.dp
import com.nsw.companion.ui.horizontal
import com.nsw.companion.ui.label
import com.nsw.companion.ui.padForSystemBars
import com.nsw.companion.ui.share
import com.nsw.companion.ui.stack
import com.nsw.companion.ui.textButton
import com.nsw.companion.ui.textColor
import com.nsw.companion.ui.themeColor
import com.nsw.companion.ui.vertical

/** Watch battery % over time. Green bands = charging. */
class BatteryActivity : Activity() {
    private lateinit var nowView: TextView
    private lateinit var graph: BatteryGraph

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LogStore.init(this)
        Battery.init(this)
        nowView = label(dim = true)
        graph = BatteryGraph(this).apply { card() }
        val root = vertical().apply {
            addView(horizontal().apply {
                share(label("Battery", 26f, bold = true))
                addView(textButton("Clear") {
                    AlertDialog.Builder(this@BatteryActivity)
                        .setMessage("Clear the battery graph?")
                        .setPositiveButton("Clear") { _, _ -> Battery.clear() }
                        .setNegativeButton("Cancel", null)
                        .show()
                })
            })
            stack(nowView, 4)
            addView(graph, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(12) })
        }
        root.padForSystemBars(extraDp = 20)
        setContentView(root)
    }

    override fun onStart() {
        super.onStart()
        Battery.onChange = ::render
        render()
    }

    override fun onStop() {
        Battery.onChange = null
        super.onStop()
    }

    private fun render() {
        val last = Battery.samples.lastOrNull()
        nowView.text = if (last == null) "No readings yet. The watch sends them while connected."
                       else "${last.bat}%${if (last.chg) " · charging" else ""} · ${Battery.samples.size} readings"
        graph.invalidate()
    }
}

private class BatteryGraph(ctx: Context) : View(ctx) {
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ctx.textColor(); textSize = ctx.dp(11).toFloat() }
    private val grid = Paint().apply { color = (ctx.textColor() and 0x00FFFFFF) or 0x22000000; strokeWidth = 1f }
    private val charging = Paint().apply { color = 0x332E7D32 }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ctx.accentColor(); style = Paint.Style.STROKE; strokeWidth = ctx.dp(2).toFloat()
        strokeJoin = Paint.Join.ROUND
    }
    private val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ctx.accentColor() }
    private val tipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (ctx.textColor() and 0x00FFFFFF) or 0xE6000000.toInt() }
    private val tipText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ctx.themeColor(android.R.attr.textColorPrimaryInverse); textSize = ctx.dp(12).toFloat()
    }

    /** The tapped reading; null after Clear or when it has been dropped. */
    private var picked: Sample? = null
    private var plotLeft = 0f
    private var plotRight = 0f

    /** Tap or drag picks the reading nearest in time to the finger. */
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val s = Battery.samples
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
        val s = Battery.samples
        val left = paddingLeft + text.measureText("100%") + context.dp(6)
        val top = paddingTop + text.textSize / 2
        val right = (width - paddingRight).toFloat()
        val bottom = height - paddingBottom - text.textSize * 2
        plotLeft = left
        plotRight = right
        fun y(bat: Int) = bottom - (bottom - top) * bat / 100f

        for (pct in 0..100 step 25) {
            c.drawLine(left, y(pct), right, y(pct), grid)
            c.drawText("$pct%", paddingLeft.toFloat(), y(pct) + text.textSize / 3, text)
        }
        if (s.isEmpty()) return

        val t0 = s.first().at
        val span = (s.last().at - t0).coerceAtLeast(1)
        fun x(at: Long) = left + (right - left) * (at - t0) / span

        // A sample's charging flag holds until the next sample.
        for (i in 0 until s.size - 1) if (s[i].chg) c.drawRect(x(s[i].at), top, x(s[i + 1].at), bottom, charging)

        if (s.size == 1) {
            c.drawCircle(left, y(s[0].bat), line.strokeWidth * 2, line)
        } else {
            val p = Path().apply { moveTo(x(s[0].at), y(s[0].bat)); s.drop(1).forEach { lineTo(x(it.at), y(it.bat)) } }
            c.drawPath(p, line)
        }

        val fmt = if (span > 24 * 3600_000L) "d MMM HH:mm" else "HH:mm"
        val first = DateFormat.format(fmt, t0).toString()
        val last = DateFormat.format(fmt, s.last().at).toString()
        val ty = bottom + text.textSize * 1.5f
        c.drawText(first, left, ty, text)
        c.drawText(last, right - text.measureText(last), ty, text)

        val p = picked?.takeIf { it in s } ?: return
        val px = x(p.at)
        val py = y(p.bat)
        c.drawLine(px, top, px, bottom, grid)
        c.drawCircle(px, py, line.strokeWidth * 2.5f, dotFill)
        val tip = "${p.bat}%${if (p.chg) " · charging" else ""} · ${DateFormat.format("d MMM HH:mm:ss", p.at)}"
        val pad = context.dp(6).toFloat()
        val w = tipText.measureText(tip) + pad * 2
        val h = tipText.textSize + pad * 2
        val tx = (px - w / 2).coerceIn(left, right - w)
        val tyTop = if (py - h - pad > top) py - h - pad else py + pad // above the dot, or below near the top
        c.drawRoundRect(tx, tyTop, tx + w, tyTop + h, pad, pad, tipBg)
        c.drawText(tip, tx + pad, tyTop + pad + tipText.textSize * 0.85f, tipText)
    }
}
