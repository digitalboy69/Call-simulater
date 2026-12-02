package com.digitalboy69.callsim

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

val PAL = arrayOf(
    intArrayOf(0xFF2B1055.toInt(), 0xFF7597DE.toInt()),
    intArrayOf(0xFF0F2027.toInt(), 0xFF2C5364.toInt()),
    intArrayOf(0xFF42275A.toInt(), 0xFF734B6D.toInt()),
    intArrayOf(0xFF1D2B64.toInt(), 0xFFB06AB3.toInt()),
    intArrayOf(0xFF134E5E.toInt(), 0xFF71B280.toInt()),
    intArrayOf(0xFF3A1C71.toInt(), 0xFFD76D77.toInt())
)

fun bg(name: String) = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, PAL[Math.abs(name.hashCode()) % PAL.size])

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.txt(t: String, sp: Float, c: Int = Color.WHITE, bold: Boolean = false) = TextView(this).apply {
    text = t; textSize = sp; setTextColor(c); gravity = Gravity.CENTER
    if (bold) typeface = Typeface.DEFAULT_BOLD
}

fun Context.circle(icon: String, col: Int, size: Int, sp: Float = 28f, onClick: () -> Unit) = TextView(this).apply {
    text = icon; textSize = sp; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(col) }
    layoutParams = LinearLayout.LayoutParams(dp(size), dp(size)).apply { setMargins(dp(22), dp(10), dp(22), dp(10)) }
    setOnClickListener { onClick() }
}

fun initials(n: String) = n.trim().split(" ").filter { it.isNotEmpty() }.take(2).joinToString("") { it.substring(0, 1).uppercase() }.ifEmpty { "?" }
