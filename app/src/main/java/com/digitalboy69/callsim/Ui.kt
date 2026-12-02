package com.digitalboy69.callsim

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.txt(t: String, sp: Float, c: Int = Color.WHITE, bold: Boolean = false) = TextView(this).apply {
    text = t; textSize = sp; setTextColor(c); gravity = Gravity.CENTER
    if (bold) typeface = Typeface.DEFAULT_BOLD
}

fun Context.icon(res: Int, size: Int, color: Int) = ImageView(this).apply {
    setImageResource(res); setColorFilter(color)
    layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
}

fun oval(color: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }

private fun Context.glow(cx: Float, cy: Float, color: Int, r: Int) = GradientDrawable().apply {
    gradientType = GradientDrawable.RADIAL_GRADIENT
    gradientRadius = dp(r).toFloat()
    setGradientCenter(cx, cy)
    colors = intArrayOf(color, color and 0x00FFFFFF)
}

// Incoming: near-black blurred background with warm glows
fun Context.darkBg(): LayerDrawable {
    val base = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF17171D.toInt(), 0xFF2E2D2F.toInt(), 0xFF0B0907.toInt()))
    return LayerDrawable(arrayOf(base, glow(0.9f, 0.62f, 0x99665A28.toInt(), 340), glow(0.05f, 0.5f, 0x66472C2A.toInt(), 300)))
}

// Outgoing / active: teal fading to deep navy
fun Context.callBg(): LayerDrawable {
    val base = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF4A8FAF.toInt(), 0xFF365B82.toInt(), 0xFF262F5E.toInt(), 0xFF121230.toInt()))
    return LayerDrawable(arrayOf(base, glow(0.0f, 0.0f, 0x334FA3C4, 380)))
}
