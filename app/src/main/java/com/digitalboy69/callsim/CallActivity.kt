package com.digitalboy69.callsim

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView

class CallActivity : Activity() {
    private val h = Handler(Looper.getMainLooper())
    private var secs = 0
    private var connected = false
    private var status: TextView? = null
    private var pulse: ValueAnimator? = null
    private val repaint = mutableListOf<() -> Unit>()
    private var name = "Unknown"
    private var num = ""
    private var label = ""
    private val DIM = 0xFF8590AB.toInt()
    private val BLUE = 0xFF4A6CF7.toInt()
    private val GRAY = 0xFF8E8E93.toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        name = intent.getStringExtra("name") ?: "Unknown"
        num = intent.getStringExtra("num") ?: ""
        label = intent.getStringExtra("label") ?: ""
        if (intent.getStringExtra("mode") == "out") outgoing() else incoming()
    }

    private fun stopRing() { try { startService(Intent(this, RingService::class.java).setAction("STOP")) } catch (e: Throwable) {} }
    private fun spacer(w: Float) = Space(this).apply { layoutParams = LinearLayout.LayoutParams(1, 0, w) }
    private fun page(bg: Drawable, top: Int, bottom: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        background = bg; setPadding(dp(20), dp(top), dp(20), dp(bottom))
    }
    private fun cell(v: View) = LinearLayout(this).apply {
        gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(0, -2, 1f); addView(v)
    }

    // =============== INCOMING ===============
    private fun incoming() {
        val r = page(darkBg(), 70, 0)
        r.addView(txt(name, 34f).apply { maxLines = 1 })
        r.addView(txt(label.ifBlank { num }, 16f, 0xFFC8C8CE.toInt()).apply { setPadding(0, dp(8), 0, 0) })
        r.addView(spacer(6.5f))
        r.addView(icon(R.drawable.ic_call_end, 36, 0xFFE0383E.toInt()))
        r.addView(txt("●", 5f, 0x66FFFFFF).apply { setPadding(0, dp(26), 0, dp(10)) })

        val outer = View(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x10FFFFFF); setStroke(dp(1), 0x33FFFFFF) }
        }
        val inner = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF0D0D0F.toInt()); setStroke(dp(4), Color.WHITE) }
        }
        val ring = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64))
            addView(outer, FrameLayout.LayoutParams(-1, -1)); addView(inner)
        }
        pulse = ValueAnimator.ofFloat(1f, 1.22f).apply {
            duration = 1100; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE
            addUpdateListener { outer.scaleX = it.animatedValue as Float; outer.scaleY = it.animatedValue as Float }
            start()
        }
        var y0 = 0f
        ring.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> y0 = e.rawY
                MotionEvent.ACTION_MOVE -> v.translationY = (e.rawY - y0).coerceIn(-dp(200).toFloat(), dp(200).toFloat())
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val d = v.translationY
                    if (d > dp(90)) { stopRing(); active() }
                    else if (d < -dp(90)) { stopRing(); finish() }
                    else v.animate().translationY(0f).setDuration(180).start()
                }
            }
            true
        }
        r.addView(ring)
        r.addView(txt("●", 5f, 0x66FFFFFF).apply { setPadding(0, dp(10), 0, 0) })
        r.addView(spacer(1f))

        val b = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, 0, dp(64)) }
        b.addView(side(R.drawable.ic_alarm, "Reminder"))
        b.addView(cell(icon(R.drawable.ic_call, 36, 0xFF19D447.toInt()).apply { setOnClickListener { stopRing(); active() } }))
        b.addView(side(R.drawable.ic_sms, "SMS"))
        r.addView(b, LinearLayout.LayoutParams(-1, -2))
        setContentView(r)
    }

    private fun side(res: Int, text: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        addView(icon(res, 26, GRAY)); addView(txt(text, 13f, GRAY).apply { setPadding(0, dp(6), 0, 0) })
        setOnClickListener { stopRing(); finish() }
    }

    // =============== OUTGOING + ACTIVE ===============
    private fun outgoing() {
        callScreen("Calling…")
        h.postDelayed({ status?.text = "Ringing" }, 1500)
        h.postDelayed({ connected = true; repaint.forEach { it() }; startTimer() }, 6500)
    }

    private fun active() { connected = true; callScreen("00:00"); startTimer() }

    private fun startTimer() {
        secs = 0
        status?.text = "00:00"
        h.postDelayed(object : Runnable {
            override fun run() { secs++; status?.text = String.format("%02d:%02d", secs / 60, secs % 60); h.postDelayed(this, 1000) }
        }, 1000)
    }

    private fun tile(res: Int, text: String, dimmed: Boolean, toggle: Boolean, fixed: Int = 0): LinearLayout {
        val i = icon(res, 26, Color.WHITE)
        val l = txt(text, 14f, Color.WHITE).apply { setPadding(0, dp(8), 0, 0) }
        var on = false
        val paint = {
            val c = if (fixed != 0) fixed else if (dimmed && !connected) DIM else if (on) BLUE else Color.WHITE
            i.setColorFilter(c); l.setTextColor(c)
        }
        repaint.add(paint); paint()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(93), 1f)
            addView(i); addView(l)
            if (toggle) setOnClickListener { if (connected || !dimmed) { on = !on; paint() } }
        }
    }

    private fun callScreen(first: String) {
        repaint.clear()
        val r = page(callBg(), 118, 32)
        r.addView(txt(name, 36f).apply { maxLines = 1 })
        r.addView(txt(num, 18f, 0xB3FFFFFF.toInt()).apply { setPadding(0, dp(6), 0, 0) })
        val s = txt(first, 18f).apply { setPadding(0, dp(28), 0, 0) }
        status = s; r.addView(s)
        r.addView(spacer(1f))

        val row1 = LinearLayout(this); val row2 = LinearLayout(this)
        row1.addView(tile(R.drawable.ic_notes, "Notes", false, false))
        row1.addView(tile(R.drawable.ic_add_call, "Add call", true, false))
        row1.addView(tile(R.drawable.ic_mic_off, "Mute", true, true))
        row2.addView(tile(R.drawable.ic_record, "Record soon", false, false, BLUE))
        row2.addView(tile(R.drawable.ic_videocam, "Video call", true, false))
        row2.addView(tile(R.drawable.ic_hold, "Hold", true, true))
        r.addView(row1, LinearLayout.LayoutParams(-1, -2)); r.addView(row2, LinearLayout.LayoutParams(-1, -2))

        val end = ImageView(this).apply {
            setImageResource(R.drawable.ic_call_end); setColorFilter(Color.WHITE)
            setPadding(dp(14), dp(14), dp(14), dp(14)); background = oval(0xFFDB4D49.toInt())
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)); setOnClickListener { finish() }
        }
        var spk = true
        val sp = icon(R.drawable.ic_volume, 28, BLUE).apply { setOnClickListener { spk = !spk; setColorFilter(if (spk) BLUE else Color.WHITE) } }
        val b = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, 0, dp(16)) }
        b.addView(cell(icon(R.drawable.ic_dialpad, 28, Color.WHITE))); b.addView(cell(end)); b.addView(cell(sp))
        r.addView(b, LinearLayout.LayoutParams(-1, dp(110)))
        setContentView(r)
    }

    override fun onBackPressed() {}
    override fun onDestroy() { pulse?.cancel(); h.removeCallbacksAndMessages(null); super.onDestroy() }
}
