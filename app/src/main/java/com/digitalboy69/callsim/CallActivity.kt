package com.digitalboy69.callsim

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView

class CallActivity : Activity() {
    private val h = Handler(Looper.getMainLooper())
    private var secs = 0
    private var status: TextView? = null
    private lateinit var name: String
    private lateinit var num: String
    private var label = ""
    private val dim = 0x99C8CCE0.toInt()
    private val blue = 0xFF5C7CFF.toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        name = intent.getStringExtra("name") ?: "Unknown"
        num = intent.getStringExtra("num") ?: ""
        label = intent.getStringExtra("label") ?: ""
        if (intent.getStringExtra("mode") == "out") outgoing() else incoming()
    }

    private fun stopRing() { startService(Intent(this, RingService::class.java).setAction("STOP")) }
    private fun spacer() = Space(this).apply { layoutParams = LinearLayout.LayoutParams(1, 0, 1f) }
    private fun col(bg: android.graphics.drawable.Drawable, top: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        background = bg; setPadding(dp(20), dp(top), dp(20), dp(36))
    }
    private fun cell(v: View) = LinearLayout(this).apply {
        gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(0, -2, 1f); addView(v)
    }

    // ---------------- INCOMING (swipe handle, red top / green bottom) ----------------
    private fun incoming() {
        val r = col(darkBg(), 110)
        r.addView(txt(name, 32f))
        r.addView(txt(label.ifBlank { num }, 17f, 0xB3FFFFFF.toInt()).apply { setPadding(0, dp(10), 0, 0) })
        r.addView(spacer())
        r.addView(txt("✆", 34f, 0xFFE53935.toInt()).apply { rotation = 135f })
        r.addView(txt("●", 6f, 0x55FFFFFF))

        val ring = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(96)).apply { setMargins(0, dp(14), 0, dp(14)) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x14FFFFFF); setStroke(dp(1), 0x33FFFFFF) }
        }
        val dot = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(54), dp(54), Gravity.CENTER)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF111111.toInt()); setStroke(dp(5), Color.WHITE) }
        }
        ring.addView(dot)
        var y0 = 0f
        ring.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> y0 = e.rawY
                MotionEvent.ACTION_MOVE -> v.translationY = (e.rawY - y0).coerceIn(-dp(230).toFloat(), dp(230).toFloat())
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val d = v.translationY
                    if (d > dp(110)) { stopRing(); active() }
                    else if (d < -dp(110)) { stopRing(); finish() }
                    else v.animate().translationY(0f).setDuration(180).start()
                }
            }
            true
        }
        r.addView(ring)
        r.addView(txt("●", 6f, 0x55FFFFFF))
        r.addView(spacer())

        val bottom = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(30), 0, dp(20)) }
        bottom.addView(sideAction("⏰︎", "Reminder"))
        bottom.addView(cell(txt("✆", 40f, 0xFF1ED760.toInt()).apply { setOnClickListener { stopRing(); active() }; setPadding(dp(20), dp(20), dp(20), dp(20)) }))
        bottom.addView(sideAction("💬︎", "SMS"))
        r.addView(bottom, LinearLayout.LayoutParams(-1, -2))
        setContentView(r)
    }

    private fun sideAction(icon: String, label: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        addView(txt(icon, 26f, 0xAAFFFFFF.toInt())); addView(txt(label, 14f, 0xAAFFFFFF.toInt()))
        setOnClickListener { stopRing(); finish() }
    }

    // ---------------- OUTGOING + ACTIVE (same screen, status text changes) ----------------
    private fun outgoing() {
        callScreen("Calling…")
        h.postDelayed({ status?.text = "Ringing" }, 1500)
        h.postDelayed({ startTimer() }, 6500)   // fake "they answered"
    }

    private fun active() { callScreen("00:00"); startTimer() }

    private fun startTimer() {
        secs = 0
        status?.text = "00:00"
        h.postDelayed(object : Runnable {
            override fun run() { secs++; status?.text = String.format("%02d:%02d", secs / 60, secs % 60); h.postDelayed(this, 1000) }
        }, 1000)
    }

    private fun tile(icon: String, label: String, color: Int, toggle: Boolean): LinearLayout {
        val i = txt(icon, 30f, color); val l = txt(label, 17f, color)
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, dp(20)); layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(i); addView(l)
            if (toggle) {
                var on = false
                setOnClickListener { on = !on; val c = if (on) blue else color; i.setTextColor(c); l.setTextColor(c) }
            }
        }
    }

    private fun callScreen(first: String) {
        val r = col(callBg(), 130)
        r.addView(txt(name, 40f))
        r.addView(txt(num, 20f, 0xAAFFFFFF.toInt()))
        status = txt(first, 22f).apply { setPadding(0, dp(36), 0, 0) }
        r.addView(status)
        r.addView(spacer())

        val w = Color.WHITE
        val row1 = LinearLayout(this); val row2 = LinearLayout(this)
        row1.addView(tile("▤", "Notes", w, false)); row1.addView(tile("＋", "Add call", dim, false)); row1.addView(tile("🎙︎", "Mute", dim, true))
        row2.addView(tile("⏺︎", "Record soon", blue, false)); row2.addView(tile("🎥︎", "Video call", dim, false)); row2.addView(tile("⏸︎", "Hold", dim, true))
        r.addView(row1, LinearLayout.LayoutParams(-1, -2)); r.addView(row2, LinearLayout.LayoutParams(-1, -2))

        val bottom = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(24), 0, 0) }
        bottom.addView(cell(txt("⠿", 36f, w)))
        bottom.addView(cell(circle("✆", 0xFFDA4F49.toInt(), 82, 34f) { finish() }.apply { rotation = 135f }))
        var spk = false
        bottom.addView(cell(txt("🔊︎", 32f, w).apply { setOnClickListener { spk = !spk; setTextColor(if (spk) blue else w) } }))
        r.addView(bottom, LinearLayout.LayoutParams(-1, -2))
        setContentView(r)
    }

    override fun onBackPressed() {}
    override fun onDestroy() { h.removeCallbacksAndMessages(null); super.onDestroy() }
}
