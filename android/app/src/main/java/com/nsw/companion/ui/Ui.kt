package com.nsw.companion.ui

import android.content.Context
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
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

// Small view helpers shared by the screens. Plain framework views, styled from the system theme.

fun Context.dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

fun Context.themeColor(attr: Int): Int {
    val a = obtainStyledAttributes(intArrayOf(attr))
    return try { a.getColor(0, Color.GRAY) } finally { a.recycle() }
}

fun Context.accentColor() = themeColor(android.R.attr.colorAccent)
fun Context.textColor() = themeColor(android.R.attr.textColorPrimary)

/** A faint tint of the text colour: reads as a card in both light and dark mode. */
private fun Context.cardColor() = (textColor() and 0x00FFFFFF) or 0x12000000

fun Context.rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
    cornerRadius = dp(radiusDp).toFloat()
    setColor(color)
}

fun Context.dot(sizeDp: Int) = View(this).apply {
    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.GRAY) }
    layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { marginEnd = dp(10) }
}

/** Rounded card background with padding; with [clickable], a ripple on tap. */
fun View.card(clickable: Boolean = false) {
    val shape = context.rounded(context.cardColor(), 16)
    background = if (clickable) {
        val ripple = (context.accentColor() and 0x00FFFFFF) or 0x33000000
        RippleDrawable(ColorStateList.valueOf(ripple), shape, null)
    } else shape
    val p = context.dp(16)
    setPadding(p, p, p, p)
}

fun Context.label(text: String = "", sizeSp: Float = 14f, bold: Boolean = false, dim: Boolean = false) =
    TextView(this).apply {
        this.text = text
        textSize = sizeSp
        if (bold) setTypeface(typeface, Typeface.BOLD)
        if (dim) alpha = 0.7f
    }

fun Context.filledButton(text: String, onClick: () -> Unit) =
    styledButton(text, android.R.style.Widget_Material_Button_Colored, onClick)

fun Context.textButton(text: String, onClick: () -> Unit) =
    styledButton(text, android.R.style.Widget_Material_Button_Borderless_Colored, onClick)

private fun Context.styledButton(text: String, style: Int, onClick: () -> Unit) =
    Button(this, null, 0, style).apply {
        this.text = text
        isAllCaps = false
        setOnClickListener { onClick() }
    }

fun Context.toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

fun Context.vertical() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
fun Context.horizontal() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }

/** Add full-width, with a gap above. */
fun LinearLayout.stack(view: View, gapDp: Int = 0) =
    addView(view, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = context.dp(gapDp) })

/** Add sharing the row's width equally with the other shared views. */
fun LinearLayout.share(view: View) = addView(view, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))

/** targetSdk 36 is always edge-to-edge: keep content clear of the status/nav bars. */
fun View.padForSystemBars(extraDp: Int = 0) {
    val extra = context.dp(extraDp)
    setOnApplyWindowInsetsListener { v, insets ->
        val bars = insets.getInsets(WindowInsets.Type.systemBars())
        v.setPadding(bars.left + extra, bars.top + extra, bars.right + extra, bars.bottom + extra)
        insets
    }
}
