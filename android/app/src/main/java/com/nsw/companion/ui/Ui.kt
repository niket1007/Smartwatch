package com.nsw.companion.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.nsw.companion.R
import com.nsw.companion.alarm.AlarmsActivity
import com.nsw.companion.battery.BatteryActivity
import com.nsw.companion.home.MainActivity
import com.nsw.companion.notify.AppsActivity
import kotlin.math.roundToInt

// Small view helpers shared by the screens. Plain framework views in the dark "Orbit" look.

/** The Orbit palette. Mint = live/connected; amber only for warnings. */
object Orbit {
    const val BG = 0xFF08090C.toInt()
    const val SURFACE = 0xFF12151B.toInt()
    const val SURFACE_DIM = 0xFF0E1116.toInt()
    const val LINE = 0xFF232833.toInt()
    const val LINE_DIM = 0xFF1A1E26.toInt()
    const val INK = 0xFFEEF1F6.toInt()
    const val INK_SOFT = 0xFFA9B1C0.toInt()
    const val DIM = 0xFF8D96A7.toInt()
    const val MUTED = 0xFF6B7385.toInt()
    const val ACCENT = 0xFF5BF0D0.toInt()
    const val WARN = 0xFFFFB25B.toInt()
    const val ERROR = 0xFFFF6B6B.toInt()

    /** [color] at [alpha] 0–255. */
    fun tint(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha shl 24)
}

val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

fun Context.dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

fun Context.themeColor(attr: Int): Int {
    val a = obtainStyledAttributes(intArrayOf(attr))
    return try { a.getColor(0, Color.GRAY) } finally { a.recycle() }
}

fun Context.accentColor() = Orbit.ACCENT
fun Context.textColor() = Orbit.INK

fun Context.rounded(color: Int, radiusDp: Int, stroke: Int? = null) = GradientDrawable().apply {
    cornerRadius = dp(radiusDp).toFloat()
    setColor(color)
    if (stroke != null) setStroke(dp(1), stroke)
}

fun Context.dot(sizeDp: Int) = View(this).apply {
    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Orbit.MUTED) }
    layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { marginEnd = dp(8) }
}

private fun View.ripple(shape: GradientDrawable) =
    RippleDrawable(ColorStateList.valueOf(Orbit.tint(Orbit.ACCENT, 0x33)), shape, null)

/** Rounded surface with a hairline border and padding; with [clickable], a ripple on tap; [dim] for "off" items. */
fun View.card(clickable: Boolean = false, dim: Boolean = false) {
    val shape = context.rounded(if (dim) Orbit.SURFACE_DIM else Orbit.SURFACE, 20, if (dim) Orbit.LINE_DIM else Orbit.LINE)
    background = if (clickable) ripple(shape) else shape
    val p = context.dp(16)
    setPadding(p, p, p, p)
}

/** The mint-tinted card for the one thing that matters most on a screen; [color] amber for a warning. */
fun View.glowCard(color: Int = Orbit.ACCENT) {
    background = context.rounded(Orbit.tint(color, 0x1A), 20, Orbit.tint(color, 0x5A))
    val p = context.dp(16)
    setPadding(p, p, p, p)
}

fun Context.label(text: String = "", sizeSp: Float = 14f, bold: Boolean = false, dim: Boolean = false) =
    TextView(this).apply {
        this.text = text
        textSize = sizeSp
        setTextColor(if (dim) Orbit.DIM else Orbit.INK)
        if (bold) typeface = MEDIUM
    }

/** Screen title. */
fun Context.title(text: String) = label(text, 30f, bold = true)

/** Large figure: times, percentages. */
fun Context.figure(text: String = "", sizeSp: Float = 34f) = label(text, sizeSp, bold = true).apply {
    letterSpacing = -0.02f
    includeFontPadding = false
}

/** Mint, the main action. */
fun Context.filledButton(text: String, onClick: () -> Unit) =
    styledButton(text, rounded(Orbit.ACCENT, 16), Orbit.BG, onClick)

/** Outlined, a secondary action. */
fun Context.textButton(text: String, onClick: () -> Unit) =
    styledButton(text, rounded(Color.TRANSPARENT, 16, Orbit.LINE), Orbit.INK_SOFT, onClick)

private fun Context.styledButton(text: String, shape: GradientDrawable, color: Int, onClick: () -> Unit) =
    Button(this, null, 0, 0).apply {
        this.text = text
        isAllCaps = false
        textSize = 15f
        typeface = MEDIUM
        setTextColor(color)
        gravity = Gravity.CENTER
        background = ripple(shape)
        minHeight = dp(48)
        minimumHeight = dp(48)
        setPadding(dp(16), 0, dp(16), 0)
        setOnClickListener { onClick() }
    }

/** Square icon-only button; size it 44dp. */
fun Context.iconButton(icon: Int, description: String, onClick: (View) -> Unit) = ImageButton(this).apply {
    setImageResource(icon)
    imageTintList = ColorStateList.valueOf(Orbit.INK_SOFT)
    background = ripple(rounded(Orbit.SURFACE, 14, Orbit.LINE))
    contentDescription = description
    setOnClickListener(onClick)
}

/** Rounded input box on the dark surface. */
fun EditText.boxed() = apply {
    background = context.rounded(Orbit.SURFACE, 16, Orbit.LINE)
    setTextColor(Orbit.INK)
    setHintTextColor(Orbit.MUTED)
    textSize = 16f
    minHeight = context.dp(48)
    setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
}

/** Small caption above a group. */
fun Context.section(text: String, accent: Boolean = false) = label(text, 13f, bold = true).apply {
    setTextColor(if (accent) Orbit.ACCENT else Orbit.DIM)
}

fun Context.toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

fun Context.vertical() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
fun Context.horizontal() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }

/** Add full-width, with a gap above. */
fun LinearLayout.stack(view: View, gapDp: Int = 0) =
    addView(view, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = context.dp(gapDp) })

/** Add sharing the row's width equally with the other shared views; [gapDp] before it. */
fun LinearLayout.share(view: View, gapDp: Int = 0) =
    addView(view, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = context.dp(gapDp) })

/** targetSdk 36 is always edge-to-edge: keep content clear of the status/nav bars. */
fun View.padForSystemBars(extraDp: Int = 0) {
    val extra = context.dp(extraDp)
    setOnApplyWindowInsetsListener { v, insets ->
        val bars = insets.getInsets(WindowInsets.Type.systemBars())
        v.setPadding(bars.left + extra, bars.top + extra, bars.right + extra, bars.bottom + extra)
        insets
    }
}

// ---- bottom navigation -------------------------------------------------------

private val TABS = listOf(
    Triple("Watch", R.drawable.ic_watch, MainActivity::class.java),
    Triple("Alarms", R.drawable.ic_alarm, AlarmsActivity::class.java),
    Triple("Apps", R.drawable.ic_bell, AppsActivity::class.java),
    Triple("Battery", R.drawable.ic_chart, BatteryActivity::class.java),
)

/**
 * The screen for a top-level tab: [content] scrolls (when [scroll]) above the bottom bar.
 * Tabs are separate activities brought to the front, so each keeps its state.
 */
fun Activity.tabScreen(content: View, current: Class<out Activity>, scroll: Boolean = true) {
    val p = dp(20)
    content.setPadding(p, p, p, p)
    val body = if (scroll) ScrollView(this).apply { addView(content); isFillViewport = true } else content

    val nav = horizontal().apply {
        background = GradientDrawable().apply { setColor(0xFF0B0D11.toInt()) }
        for ((name, icon, cls) in TABS) {
            val on = cls == current
            val color = if (on) Orbit.ACCENT else Orbit.DIM
            share(TextView(this@tabScreen).apply {
                text = name
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(color)
                if (on) typeface = MEDIUM
                setCompoundDrawablesWithIntrinsicBounds(0, icon, 0, 0)
                compoundDrawableTintList = ColorStateList.valueOf(color)
                compoundDrawablePadding = dp(4)
                setPadding(0, dp(10), 0, dp(10))
                contentDescription = name
                isSelected = on
                if (!on) {
                    background = ripple(rounded(Color.TRANSPARENT, 16))
                    setOnClickListener {
                        startActivity(Intent(this@tabScreen, cls).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                    }
                }
            })
        }
    }
    val hairline = View(this).apply { setBackgroundColor(Orbit.LINE_DIM) }

    val root = vertical().apply {
        setBackgroundColor(Orbit.BG)
        addView(body, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        addView(hairline, LinearLayout.LayoutParams(MATCH_PARENT, dp(1)))
        addView(nav, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }
    // Top inset on the content, bottom inset under the bar.
    root.setOnApplyWindowInsetsListener { v, insets ->
        val bars = insets.getInsets(WindowInsets.Type.systemBars())
        v.setPadding(bars.left, bars.top, bars.right, 0)
        nav.setPadding(dp(8), 0, dp(8), bars.bottom)
        insets
    }
    setContentView(root)
}
