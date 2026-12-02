package com.digitalboy69.callsim

import android.Manifest
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val MUTED = 0xFF9A93C7.toInt()
    private val INK = 0xFF1B1340.toInt()
    private var delay = 5
    private var outgoing = false
    private var sel = 0
    private var endAt = 0L
    private var pending: PendingIntent? = null
    private var contacts = mutableListOf<Contact>()
    private val h = Handler(Looper.getMainLooper())
    private val chips = mutableListOf<Pair<TextView, Int>>()
    private val tabs = mutableListOf<Pair<TextView, Boolean>>()
    private lateinit var list: LinearLayout
    private lateinit var go: TextView
    private lateinit var delayRow: View
    private var drift: ValueAnimator? = null

    private val tick = object : Runnable {
        override fun run() {
            val s = ((endAt - System.currentTimeMillis()) / 1000).toInt()
            if (endAt == 0L || s <= 0) { stopCount(); return }
            go.text = "Ringing in " + String.format("%d:%02d", s / 60, s % 60) + "  ·  tap to cancel"
            h.postDelayed(this, 250)
        }
    }

    private fun rr(color: Int, r: Int, stroke: Int = 0, sw: Int = 1) = GradientDrawable().apply {
        cornerRadius = dp(r).toFloat(); setColor(color); if (stroke != 0) setStroke(dp(sw), stroke)
    }

    private fun glow(cx: Float, cy: Float, color: Int, r: Int) = GradientDrawable().apply {
        gradientType = GradientDrawable.RADIAL_GRADIENT; gradientRadius = dp(r).toFloat()
        setGradientCenter(cx, cy); colors = intArrayOf(color, color and 0x00FFFFFF)
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.READ_PHONE_STATE), 1)
        else requestPermissions(arrayOf(Manifest.permission.READ_PHONE_STATE), 1)
        contacts = Contacts.load(this)

        val bg = LayerDrawable(arrayOf(
            GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF1A0F3D.toInt(), 0xFF0F0B24.toInt(), 0xFF07060F.toInt())),
            glow(0.9f, 0.04f, 0x668B5CF6, 380), glow(0.0f, 0.7f, 0x44EC4899, 340)))
        val sv = ScrollView(this).apply { isFillViewport = true; isVerticalScrollBarEnabled = false; background = bg }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(60), dp(20), dp(32)) }
        sv.addView(content)

        // ---- header
        content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(txt("Call Simulator", 32f, Color.WHITE, true).apply { gravity = Gravity.START })
            addView(txt("Fake a call, walk away smoothly.", 14f, MUTED).apply { gravity = Gravity.START; setPadding(0, dp(4), 0, dp(20)) })
        })

        // ---- mode segmented control
        val seg = LinearLayout(this).apply { background = rr(0x1AFFFFFF, 20); setPadding(dp(4), dp(4), dp(4), dp(4)) }
        listOf("Incoming" to false, "Outgoing" to true).forEach { (l, v) ->
            val t = txt(l, 14f, Color.WHITE, true).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f)
                setOnClickListener { outgoing = v; refresh() }
            }
            tabs.add(t to v); seg.addView(t)
        }
        content.addView(seg)

        // ---- contacts
        val add = txt("+  New", 13f, Color.WHITE, true).apply {
            background = rr(0x338B5CF6, 16, 0x668B5CF6); setPadding(dp(16), dp(8), dp(16), dp(8))
            setOnClickListener { addContact() }
        }
        content.addView(section("Who is calling", add))
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(list)
        renderContacts()

        // ---- delay chips
        content.addView(section("Ring in (incoming)", null))
        val delays = LinearLayout(this)
        listOf("Now" to 0, "5s" to 5, "15s" to 15, "30s" to 30, "1m" to 60, "5m" to 300).forEach { (l, v) ->
            val c = txt(l, 14f, Color.WHITE, true).apply {
                setPadding(dp(20), 0, dp(20), 0)
                layoutParams = LinearLayout.LayoutParams(-2, dp(42)).apply { rightMargin = dp(8) }
                setOnClickListener { delay = v; refresh() }
            }
            chips.add(c to v); delays.addView(c)
        }
        delayRow = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(delays) }
        content.addView(delayRow)

        // ---- main button
        go = txt("Schedule call", 18f, Color.WHITE, true).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFF8B5CF6.toInt(), 0xFFEC4899.toInt())).apply { cornerRadius = dp(30).toFloat() }
            layoutParams = LinearLayout.LayoutParams(-1, dp(60)).apply { topMargin = dp(30) }
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
                }
                false
            }
            setOnClickListener { if (endAt > 0L) cancelScheduled() else start() }
        }
        content.addView(go)
        content.addView(txt("After scheduling, lock your phone. It rings with your real ringtone.", 12f, MUTED).apply { setPadding(0, dp(14), 0, 0) })

        setContentView(sv)
        refresh()
        CrashLog.show(this)

        // entrance animation
        for (i in 0 until content.childCount) {
            val v = content.getChildAt(i)
            v.alpha = 0f; v.translationY = dp(22).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(i * 70L).setDuration(450).start()
        }
        // drifting glows
        val g1 = bg.getDrawable(1) as GradientDrawable
        val g2 = bg.getDrawable(2) as GradientDrawable
        drift = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 8000; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE
            addUpdateListener {
                val f = it.animatedValue as Float
                g1.setGradientCenter(0.9f - 0.3f * f, 0.04f + 0.12f * f)
                g2.setGradientCenter(0.0f + 0.3f * f, 0.7f - 0.12f * f)
            }
            start()
        }
    }

    override fun onResume() { super.onResume(); (application as App).startWatcher() }
    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, r: IntArray) { (application as App).startWatcher() }
    override fun onDestroy() { drift?.cancel(); h.removeCallbacks(tick); super.onDestroy() }

    private fun section(title: String, action: View?) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(28), 0, dp(12))
        addView(txt(title.uppercase(), 12f, MUTED, true).apply {
            gravity = Gravity.START; letterSpacing = 0.1f
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        if (action != null) addView(action)
    }

    // ---------- contacts ----------
    private fun renderContacts() {
        list.removeAllViews()
        if (contacts.isEmpty()) {
            list.addView(txt("No contacts yet. Tap  + New  to add one.", 14f, MUTED).apply { setPadding(0, dp(16), 0, dp(16)) })
            return
        }
        if (sel >= contacts.size) sel = contacts.size - 1
        contacts.forEachIndexed { i, c -> list.addView(card(i, c)) }
    }

    private fun card(i: Int, c: Contact): LinearLayout {
        val on = i == sel
        val avatar = txt(Contacts.initial(c.name), 18f, Color.WHITE, true).apply {
            layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)); background = Contacts.avatar(c.name)
        }
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14) }
            addView(txt(c.name, 17f, Color.WHITE, true).apply { gravity = Gravity.START; maxLines = 1 })
            addView(txt(c.num + (if (c.label.isNotBlank()) "   •   " + c.label else ""), 13f, MUTED).apply { gravity = Gravity.START; maxLines = 1; setPadding(0, dp(3), 0, 0) })
        }
        val del = icon(R.drawable.ic_delete, 44, 0xFF8C86B5.toInt()).apply {
            setPadding(dp(11), dp(11), dp(11), dp(11)); setOnClickListener { confirmDelete(i) }
        }
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(12), dp(6), dp(12))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
            background = if (on) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0x558B5CF6, 0x55EC4899)).apply {
                cornerRadius = dp(22).toFloat(); setStroke(dp(2), 0xAAFFFFFF.toInt())
            } else rr(0x12FFFFFF, 22, 0x1AFFFFFF)
            addView(avatar); addView(info); addView(del)
            setOnClickListener { sel = i; renderContacts() }
        }
    }

    private fun addContact() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(8), dp(24), 0) }
        val n = EditText(this).apply { hint = "Name (emojis ok)"; inputType = InputType.TYPE_CLASS_TEXT }
        val p = EditText(this).apply { hint = "Phone number"; inputType = InputType.TYPE_CLASS_PHONE }
        val l = EditText(this).apply { hint = "Label (e.g. Kerala Mobile Telephony)"; inputType = InputType.TYPE_CLASS_TEXT }
        box.addView(n); box.addView(p); box.addView(l)
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert).setTitle("New contact").setView(box)
            .setPositiveButton("Save") { _, _ ->
                val name = n.text.toString().trim()
                if (name.isNotEmpty()) {
                    contacts.add(Contact(name, p.text.toString().trim(), l.text.toString().trim()))
                    Contacts.save(this, contacts); sel = contacts.size - 1; renderContacts()
                }
            }.setNegativeButton("Cancel", null).show()
    }

    private fun confirmDelete(i: Int) {
        val c = contacts[i]
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert).setTitle("Delete " + c.name + "?")
            .setPositiveButton("Delete") { _, _ ->
                contacts.removeAt(i)
                if (sel > i || sel >= contacts.size) sel = maxOf(0, sel - 1)
                Contacts.save(this, contacts); renderContacts()
            }.setNegativeButton("Cancel", null).show()
    }

    // ---------- styling ----------
    private fun refresh() {
        chips.forEach { (c, v) ->
            val on = v == delay
            c.setTextColor(if (on) INK else Color.WHITE); c.background = rr(if (on) Color.WHITE else 0x1FFFFFFF, 21)
        }
        tabs.forEach { (t, v) ->
            val on = v == outgoing
            t.setTextColor(if (on) INK else Color.WHITE); t.background = rr(if (on) Color.WHITE else 0, 16)
        }
        delayRow.animate().alpha(if (outgoing) 0.3f else 1f).setDuration(200).start()
        if (endAt == 0L) go.text = if (outgoing) "Start outgoing call" else "Schedule call"
    }

    // ---------- scheduling ----------
    private fun stopCount() { endAt = 0L; h.removeCallbacks(tick); refresh() }

    private fun cancelScheduled() {
        pending?.let { getSystemService(AlarmManager::class.java).cancel(it) }
        stopCount(); Toast.makeText(this, "Call cancelled", Toast.LENGTH_SHORT).show()
    }

    private fun start() {
        if (contacts.isEmpty()) { Toast.makeText(this, "Add a contact first", Toast.LENGTH_SHORT).show(); return }
        val c = contacts[sel]
        val extras = Intent().putExtra("name", c.name).putExtra("num", c.num).putExtra("label", c.label)
        if (outgoing) {
            startActivity(Intent(this, CallActivity::class.java).putExtras(extras).putExtra("mode", "out"))
            return
        }
        val at = System.currentTimeMillis() + maxOf(delay, 1) * 1000L
        val fire = PendingIntent.getBroadcast(this, 0, Intent(this, CallReceiver::class.java).putExtras(extras),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val show = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val am = getSystemService(AlarmManager::class.java)
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                try { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + packageName))) } catch (e: Throwable) {}
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
            } else {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), fire)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
        }
        pending = fire; endAt = at; h.post(tick)
    }
}
