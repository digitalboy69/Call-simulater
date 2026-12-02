package com.digitalboy69.callsim

import android.app.Activity
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView

class CallActivity : Activity() {
    private val h = Handler(Looper.getMainLooper())
    private var secs = 0
    private lateinit var name: String
    private lateinit var tick: Runnable

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        name = intent.getStringExtra("name") ?: "Unknown"
        incoming(intent.getStringExtra("num") ?: "")
    }

    private fun stopRing() { startService(Intent(this, RingService::class.java).setAction("STOP")) }

    private fun root(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        background = bg(name); setPadding(dp(24), dp(90), dp(24), dp(56))
    }

    private fun spacer() = Space(this).apply { layoutParams = LinearLayout.LayoutParams(1, 0, 1f) }

    private fun row(vararg v: TextView) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
        v.forEach { addView(it) }
    }

    private fun incoming(num: String) {
        val r = root()
        r.addView(txt("mobile", 16f, 0xCCFFFFFF.toInt()))
        r.addView(txt(name, 38f))
        r.addView(txt(num, 16f, 0xCCFFFFFF.toInt()))
        r.addView(spacer())
        r.addView(circle(initials(name), 0x33FFFFFF, 130, 38f) {})
        r.addView(spacer())
        r.addView(row(
            circle("✕", 0xFFFF453A.toInt(), 76) { stopRing(); finish() },
            circle("✆", 0xFF30D158.toInt(), 76) { stopRing(); active() }
        ))
        r.addView(row(txt("Decline", 13f), txt("Accept", 13f)))
        setContentView(r)
    }

    private fun toggle(icon: String): TextView = circle(icon, 0x33FFFFFF, 64, 22f) {}.also { v ->
        var on = false
        v.setOnClickListener {
            on = !on
            (v.background as GradientDrawable).setColor(if (on) 0xFFFFFFFF.toInt() else 0x33FFFFFF)
            v.setTextColor(if (on) 0xFF1B1340.toInt() else 0xFFFFFFFF.toInt())
        }
    }

    private fun active() {
        val r = root()
        val timer = txt("00:00", 18f, 0xCCFFFFFF.toInt())
        r.addView(txt(name, 38f)); r.addView(timer)
        r.addView(spacer())
        r.addView(circle(initials(name), 0x33FFFFFF, 110, 34f) {})
        r.addView(spacer())
        r.addView(row(toggle("🎙"), toggle("⌨"), toggle("🔊")))
        r.addView(row(toggle("＋"), toggle("🎥"), toggle("⏸")))
        r.addView(row(circle("✆", 0xFFFF453A.toInt(), 76) { finish() }))
        setContentView(r)
        tick = object : Runnable {
            override fun run() { secs++; timer.text = String.format("%02d:%02d", secs / 60, secs % 60); h.postDelayed(this, 1000) }
        }
        h.postDelayed(tick, 1000)
    }

    override fun onBackPressed() {}
    override fun onDestroy() { h.removeCallbacksAndMessages(null); super.onDestroy() }
}
