package com.digitalboy69.callsim

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.txt(t: String, sp: Float, c: Int = Color.WHITE, bold: Boolean = false) = TextView(this).apply {
    text = t; textSize = sp; setTextColor(c); gravity = Gravity.CENTER
    if (bold) typeface = Typeface.DEFAULT_BOLD
}

fun Context.circle(icon: String, col: Int, size: Int, sp: Float = 28f, onClick: () -> Unit) = TextView(this).apply {
    text = icon; textSize = sp; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(col) }
    layoutParams = LinearLayout.LayoutParams(dp(size), dp(size)).apply { setMargins(dp(10), dp(10), dp(10), dp(10)) }
    setOnClickListener { onClick() }
}

// Dark blurred incoming-call background (warm glow bottom-right)
fun Context.darkBg(): LayerDrawable {
    val base = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF17171D.toInt(), 0xFF2B2A2C.toInt(), 0xFF0A0806.toInt()))
    val glow = GradientDrawable().apply {
        gradientType = GradientDrawable.RADIAL_GRADIENT
        gradientRadius = dp(380).toFloat()
        setGradientCenter(0.85f, 0.68f)
        colors = intArrayOf(0x88685A28.toInt(), 0x00000000)
    }
    return LayerDrawable(arrayOf(base, glow))
}

// Teal-to-navy background for outgoing / active call
fun callBg() = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF4A8DAE.toInt(), 0xFF2E4A78.toInt(), 0xFF14132E.toInt()))
