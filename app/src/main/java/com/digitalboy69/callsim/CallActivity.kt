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
import android.provider.CallLog
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView

class CallActivity : Activity() {
    private val h = Handler(Looper.getMainLooper())
    private var secs = 0
    private var connected = false
    private var isIncoming = false
    private var status: TextView? = null
    private var drift: ValueAnimator? = null
    private val repaint = mutableListOf<() -> Unit>()
    private var name = "Unknown"
    private var num = ""
    private var label = ""
    private val ringStart = System.currentTimeMillis()
    private var connectedAt = 0L
    private var result = CallLog.Calls.MISSED_TYPE
    private val DIM = 0xFF8590AB.toInt()
    private val BLUE = 0xFF4A6CF7.toInt()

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

    private fun svc(action: String) { try { startService(Intent(this, RingService::class.java).setAction(action)) } catch (e: Throwable) {} }
    private fun decline() { result = CallLog.Calls.REJECTED_TYPE; svc("STOP"); finish() }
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
        isIncoming = true
        val bgd = darkBg()
        val r = page(bgd, 70, 0)
        r.setPadding(0, dp(70), 0, 0)
        val n = txt(name, 34f).apply { maxLines = 1 }
        val l = txt(label.ifBlank { num }, 16f, 0xFFC8C8CE.toInt()).apply { setPadding(0, dp(8), 0, 0) }
        r.addView(n); r.addView(l)
        val sw = SwipeCall(this, { svc("STOP"); active() }, { decline() }, { decline() })
        r.addView(sw, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(r)

        listOf(n, l).forEachIndexed { i, v ->
            v.alpha = 0f; v.translationY = -dp(18).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(i * 90L).setDuration(450).start()
        }
        sw.alpha = 0f; sw.translationY = dp(30).toFloat()
        sw.animate().alpha(1f).translationY(0f).setDuration(550).start()

        val g1 = bgd.getDrawable(1) as GradientDrawable
        val g2 = bgd.getDrawable(2) as GradientDrawable
        drift = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 7000; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE
            addUpdateListener {
                val f = it.animatedValue as Float
                g1.setGradientCenter(0.9f - 0.25f * f, 0.62f + 0.10f * f)
                g2.setGradientCenter(0.05f + 0.30f * f, 0.50f - 0.10f * f)
            }
            start()
        }
        h.postDelayed({ if (!connected) { result = CallLog.Calls.MISSED_TYPE; svc("MISS"); finish() } },
            intent.extras.intOr("ring_for", Prefs.getInt(this, "timeout", 45)) * 1000L)
    }

    override fun onKeyDown(k: Int, e: KeyEvent): Boolean {
        if (isIncoming && !connected && (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN)) { svc("MUTE"); return true }
        return super.onKeyDown(k, e)
    }

    // =============== OUTGOING + ACTIVE ===============
    private fun outgoing() {
        result = CallLog.Calls.OUTGOING_TYPE
        callScreen("Calling…")
        h.postDelayed({ status?.text = "Ringing" }, 1000)
        h.postDelayed({ connected = true; connectedAt = System.currentTimeMillis(); repaint.forEach { it() }; startTimer() },
            intent.extras.intOr("answer_after", Prefs.getInt(this, "outdelay", 6)) * 1000L)
    }

    private fun active() {
        connected = true; isIncoming = false; connectedAt = System.currentTimeMillis()
        result = CallLog.Calls.INCOMING_TYPE
        h.removeCallbacksAndMessages(null)
        drift?.cancel()
        callScreen("00:00"); startTimer()
    }

    private fun startTimer() {
        secs = 0
        status?.text = "00:00"
        h.postDelayed(object : Runnable {
            override fun run() { secs++; status?.text = String.format("%02d:%02d", secs / 60, secs % 60); h.postDelayed(this, 1000) }
        }, 1000)
        val talk = intent.extras.intOr("talk_for", 0)
        if (talk > 0) h.postDelayed({ finish() }, talk * 1000L)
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
        r.alpha = 0f; r.animate().alpha(1f).setDuration(260).start()
    }

    override fun onBackPressed() {}

    override fun onDestroy() {
        drift?.cancel(); h.removeCallbacksAndMessages(null)
        val dur = if (connectedAt > 0) ((System.currentTimeMillis() - connectedAt) / 1000).toInt() else 0
        CallLogStore.write(this, name, num, result, ringStart, dur)
        super.onDestroy()
    }
}
