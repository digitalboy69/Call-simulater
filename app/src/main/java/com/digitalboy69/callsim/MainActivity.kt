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
import android.provider.CallLog
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val MUTED = 0xFF9A93C7.toInt()
    private val GRAY = 0xFF8E8E93.toInt()
    private val INK = 0xFF1B1340.toInt()
    private val LAV = 0xFFCDB8F5.toInt()
    private val DARK = android.R.style.Theme_Material_Dialog_Alert
    private var page = 0
    private var logTab = 0
    private var delay = 0
    private var outgoing = false
    private var sel = 0
    private var endAt = 0L
    private var pending: PendingIntent? = null
    private var contacts = mutableListOf<Contact>()
    private val h = Handler(Looper.getMainLooper())
    private val chips = mutableListOf<Pair<TextView, Int>>()
    private val tabs = mutableListOf<Pair<TextView, Boolean>>()
    private val navItems = mutableListOf<Pair<ImageView, TextView>>()
    private val logTabs = mutableListOf<Pair<TextView, View>>()
    private lateinit var root: LinearLayout
    private lateinit var body: LinearLayout
    private lateinit var title: TextView
    private lateinit var home: ScrollView
    private lateinit var homeBg: LayerDrawable
    private lateinit var logsBox: LinearLayout
    private lateinit var logList: LinearLayout
    private lateinit var list: LinearLayout
    private lateinit var go: TextView
    private lateinit var delayRow: View
    private var drift: ValueAnimator? = null

    private val tick = object : Runnable {
        override fun run() {
            val ms = endAt - System.currentTimeMillis()
            if (endAt == 0L || ms <= 0) { stopCount(); return }
            val s = ((ms + 999) / 1000).toInt()
            go.text = "Ringing in " + String.format("%d:%02d", s / 60, s % 60) + "  ·  tap to cancel"
            h.postDelayed(this, 200)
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
        val need = arrayListOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG)
        if (Build.VERSION.SDK_INT >= 33) need.add(Manifest.permission.POST_NOTIFICATIONS)
        requestPermissions(need.toTypedArray(), 1)
        contacts = Contacts.load(this)
        delay = Prefs.getInt(this, "delay", 0)

        homeBg = LayerDrawable(arrayOf(
            GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF1A0F3D.toInt(), 0xFF0F0B24.toInt(), 0xFF07060F.toInt())),
            glow(0.9f, 0.04f, 0x668B5CF6, 380), glow(0.0f, 0.7f, 0x44EC4899, 340)))

        buildHome(); buildLogs()

        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_logo)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { rightMargin = dp(12) }
        }
        title = txt("Call Simulator", 26f, Color.WHITE, true).apply { gravity = Gravity.START; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        val more = icon(R.drawable.ic_more, 48, Color.WHITE).apply { setPadding(dp(12), dp(12), dp(12), dp(12)); setOnClickListener { menu(it) } }
        root.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(20), dp(50), dp(8), dp(6))
            addView(logo); addView(title); addView(more)
        })
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        root.addView(body)

        val nav = LinearLayout(this).apply { setPadding(0, dp(6), 0, dp(22)); setBackgroundColor(0xFF0B0B10.toInt()) }
        listOf(R.drawable.ic_call to "Simulate", R.drawable.ic_history to "Logs").forEachIndexed { i, (r, l) ->
            val ic = icon(r, 26, GRAY); val tv = txt(l, 12f, GRAY).apply { setPadding(0, dp(4), 0, 0) }
            nav.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f); setPadding(0, dp(8), 0, dp(4))
                addView(ic); addView(tv); setOnClickListener { setPage(i) }
            })
            navItems.add(ic to tv)
        }
        root.addView(nav)
        setContentView(root)
        setPage(0)
        CrashLog.show(this)

        val content = home.getChildAt(0) as LinearLayout
        for (i in 0 until content.childCount) {
            val v = content.getChildAt(i)
            v.alpha = 0f; v.translationY = dp(22).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(i * 70L).setDuration(450).start()
        }
        val g1 = homeBg.getDrawable(1) as GradientDrawable
        val g2 = homeBg.getDrawable(2) as GradientDrawable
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

    override fun onResume() { super.onResume(); (application as App).startWatcher(); if (page == 1) renderLogs() }
    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, r: IntArray) { (application as App).startWatcher(); if (page == 1) renderLogs() }
    override fun onDestroy() { drift?.cancel(); h.removeCallbacks(tick); super.onDestroy() }

    private fun setPage(p: Int) {
        page = p; body.removeAllViews()
        if (p == 0) { body.addView(home); title.text = "Call Simulator"; root.background = homeBg }
        else { body.addView(logsBox); title.text = "Logs"; root.setBackgroundColor(Color.BLACK); renderLogs() }
        navItems.forEachIndexed { i, (ic, tv) -> val c = if (i == p) LAV else GRAY; ic.setColorFilter(c); tv.setTextColor(c) }
        body.alpha = 0f; body.animate().alpha(1f).setDuration(220).start()
    }

    // ================= HOME =================
    private fun section(t: String, action: View?) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(26), 0, dp(12))
        addView(txt(t.uppercase(), 12f, MUTED, true).apply { gravity = Gravity.START; letterSpacing = 0.1f; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        if (action != null) addView(action)
    }

    private fun buildHome() {
        home = ScrollView(this).apply { isFillViewport = true; isVerticalScrollBarEnabled = false; layoutParams = LinearLayout.LayoutParams(-1, -1) }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(4), dp(20), dp(24)) }
        home.addView(content)
        content.addView(txt("Fake a call, walk away smoothly.", 14f, MUTED).apply { gravity = Gravity.START; setPadding(0, 0, 0, dp(16)) })

        val seg = LinearLayout(this).apply { background = rr(0x1AFFFFFF, 20); setPadding(dp(4), dp(4), dp(4), dp(4)) }
        listOf("Incoming" to false, "Outgoing" to true).forEach { (l, v) ->
            val t = txt(l, 14f, Color.WHITE, true).apply { layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f); setOnClickListener { outgoing = v; refresh() } }
            tabs.add(t to v); seg.addView(t)
        }
        content.addView(seg)

        val add = txt("+  New", 13f, Color.WHITE, true).apply {
            background = rr(0x338B5CF6, 16, 0x668B5CF6); setPadding(dp(16), dp(8), dp(16), dp(8)); setOnClickListener { addContact() }
        }
        content.addView(section("Who is calling", add))
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(list); renderContacts()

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
        refresh()
    }

    private fun renderContacts() {
        list.removeAllViews()
        if (contacts.isEmpty()) { list.addView(txt("No contacts yet. Tap  + New  to add one.", 14f, MUTED).apply { setPadding(0, dp(16), 0, dp(16)) }); return }
        if (sel >= contacts.size) sel = contacts.size - 1
        contacts.forEachIndexed { i, c -> list.addView(card(i, c)) }
    }

    private fun card(i: Int, c: Contact): LinearLayout {
        val on = i == sel
        val avatar = txt(Contacts.initial(c.name), 18f, Color.WHITE, true).apply { layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)); background = Contacts.avatar(c.name) }
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14) }
            addView(txt(c.name, 17f, Color.WHITE, true).apply { gravity = Gravity.START; maxLines = 1 })
            addView(txt(c.num + (if (c.label.isNotBlank()) "   •   " + c.label else ""), 13f, MUTED).apply { gravity = Gravity.START; maxLines = 1; setPadding(0, dp(3), 0, 0) })
        }
        val del = icon(R.drawable.ic_delete, 44, 0xFF8C86B5.toInt()).apply { setPadding(dp(11), dp(11), dp(11), dp(11)); setOnClickListener { confirmDelete(i) } }
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(12), dp(6), dp(12))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
            background = if (on) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0x558B5CF6, 0x55EC4899)).apply { cornerRadius = dp(22).toFloat(); setStroke(dp(2), 0xAAFFFFFF.toInt()) } else rr(0x12FFFFFF, 22, 0x1AFFFFFF)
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
        AlertDialog.Builder(this, DARK).setTitle("New contact").setView(box)
            .setPositiveButton("Save") { _, _ ->
                val name = n.text.toString().trim()
                if (name.isNotEmpty()) { contacts.add(Contact(name, p.text.toString().trim(), l.text.toString().trim())); Contacts.save(this, contacts); sel = contacts.size - 1; renderContacts() }
            }.setNegativeButton("Cancel", null).show()
    }

    private fun confirmDelete(i: Int) {
        AlertDialog.Builder(this, DARK).setTitle("Delete " + contacts[i].name + "?")
            .setPositiveButton("Delete") { _, _ ->
                contacts.removeAt(i)
                if (sel > i || sel >= contacts.size) sel = maxOf(0, sel - 1)
                Contacts.save(this, contacts); renderContacts()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun refresh() {
        chips.forEach { (c, v) -> val on = v == delay; c.setTextColor(if (on) INK else Color.WHITE); c.background = rr(if (on) Color.WHITE else 0x1FFFFFFF, 21) }
        tabs.forEach { (t, v) -> val on = v == outgoing; t.setTextColor(if (on) INK else Color.WHITE); t.background = rr(if (on) Color.WHITE else 0, 16) }
        delayRow.animate().alpha(if (outgoing) 0.3f else 1f).setDuration(200).start()
        if (endAt == 0L) go.text = if (outgoing) "Start outgoing call" else if (delay == 0) "Call me now" else "Schedule call"
    }

    // ================= LOGS =================
    private fun buildLogs() {
        logsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tabRow = LinearLayout(this); val lineRow = LinearLayout(this)
        listOf("ALL", "MISSED").forEachIndexed { i, l ->
            val t = txt(l, 16f, Color.WHITE).apply { layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f); setOnClickListener { logTab = i; renderLogs() } }
            val u = View(this).apply { layoutParams = LinearLayout.LayoutParams(0, dp(3), 1f) }
            tabRow.addView(t); lineRow.addView(u); logTabs.add(t to u)
        }
        logsBox.addView(tabRow); logsBox.addView(lineRow)
        logList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        logsBox.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(logList); layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) })
        val fab = icon(R.drawable.ic_dialpad, 64, INK).apply { setPadding(dp(19), dp(19), dp(19), dp(19)); background = oval(0xFFD0BCFF.toInt()); setOnClickListener { setPage(0) } }
        logsBox.addView(LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(10)); addView(fab) })
    }

    private fun renderLogs() {
        logTabs.forEachIndexed { i, (t, u) -> t.alpha = if (i == logTab) 1f else 0.7f; u.setBackgroundColor(if (i == logTab) LAV else 0x22FFFFFF) }
        logList.removeAllViews()
        if (!CallLogStore.can(this, Manifest.permission.READ_CALL_LOG)) {
            logList.addView(txt("Allow call log access to see and save your calls here.", 15f, GRAY).apply { setPadding(dp(30), dp(60), dp(30), dp(16)) })
            logList.addView(txt("Allow", 15f, INK, true).apply {
                background = rr(LAV, 20); setPadding(dp(28), dp(12), dp(28), dp(12))
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL }
                setOnClickListener { requestPermissions(arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG), 1) }
            })
            return
        }
        val all = CallLogStore.read(this).filter { logTab == 0 || it.type == CallLog.Calls.MISSED_TYPE }
        if (all.isEmpty()) logList.addView(txt("No calls yet", 15f, GRAY).apply { setPadding(0, dp(60), 0, 0) })
        all.forEach { logList.addView(logRow(it)) }
    }

    private fun logRow(e: LogEntry): LinearLayout {
        val missed = e.type == CallLog.Calls.MISSED_TYPE
        val named = e.name.isNotBlank()
        val sub = (if (named) e.num else e.geo.ifBlank { "Unknown location" }) + (if (e.dur > 0) "   ·   " + dur(e.dur) else "")
        val left: View = when (e.type) {
            CallLog.Calls.OUTGOING_TYPE -> icon(R.drawable.ic_call_made, 20, GRAY)
            CallLog.Calls.MISSED_TYPE -> icon(R.drawable.ic_call_missed, 20, 0xFFE5534B.toInt())
            else -> View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)) }
        }
        (left.layoutParams as LinearLayout.LayoutParams).rightMargin = dp(18)
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(txt(if (named) e.name else e.num, 20f, if (missed) 0xFFE5534B.toInt() else Color.WHITE).apply { gravity = Gravity.START; maxLines = 1 })
            addView(txt(sub, 14f, 0xFF9A9A9A.toInt()).apply { gravity = Gravity.START; maxLines = 1; setPadding(0, dp(4), 0, 0) })
        }
        val time = txt(timeLabel(e.date), 15f, 0xFF9A9A9A.toInt()).apply { setPadding(dp(8), 0, dp(12), 0) }
        val inf = icon(R.drawable.ic_info, 26, GRAY)
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(20), dp(16), dp(20), dp(16))
            addView(left); addView(info); addView(time); addView(inf)
            setOnClickListener { showLog(e) }
        }
    }

    private fun timeLabel(ms: Long): String {
        val c = Calendar.getInstance(); val n = Calendar.getInstance(); c.timeInMillis = ms
        val loc = Locale.getDefault()
        return when {
            c.get(Calendar.YEAR) == n.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == n.get(Calendar.DAY_OF_YEAR) -> SimpleDateFormat("hh:mm a", loc).format(Date(ms))
            c.get(Calendar.YEAR) == n.get(Calendar.YEAR) -> SimpleDateFormat("MMM d", loc).format(Date(ms))
            else -> SimpleDateFormat("MMM d, yyyy", loc).format(Date(ms))
        }
    }

    private fun dur(s: Long): String = when {
        s < 60 -> s.toString() + "s"
        s < 3600 -> (s / 60).toString() + "m " + (s % 60) + "s"
        else -> (s / 3600).toString() + "h " + ((s % 3600) / 60) + "m " + (s % 60) + "s"
    }

    private fun showLog(e: LogEntry) {
        val loc = Locale.getDefault()
        val kind = when (e.type) { 1 -> "Incoming"; 2 -> "Outgoing"; 3 -> "Missed"; 5 -> "Declined"; else -> "Other" }
        val msg = "Type:  " + kind + "\nNumber:  " + e.num +
            "\nDate:  " + SimpleDateFormat("EEE, d MMM yyyy", loc).format(Date(e.date)) +
            "\nTime:  " + SimpleDateFormat("hh:mm:ss a", loc).format(Date(e.date)) +
            "\nDuration:  " + dur(e.dur) + "  (" + e.dur + " sec)"
        val b = AlertDialog.Builder(this, DARK).setTitle(if (e.name.isNotBlank()) e.name else e.num).setMessage(msg).setPositiveButton("Close", null)
        if (CallLogStore.can(this, Manifest.permission.WRITE_CALL_LOG)) b.setNeutralButton("Delete") { _, _ -> CallLogStore.delete(this, e.id); renderLogs() }
        b.show()
    }

    // ================= 3-DOT MENU =================
    private fun menu(anchor: View) {
        val m = PopupMenu(this, anchor)
        fun chk(id: Int, t: String, on: Boolean) { val it = m.menu.add(0, id, 0, t); it.isCheckable = true; it.isChecked = on }
        chk(1, "Play ringtone", Prefs.getBool(this, "ring", true))
        chk(2, "Vibrate while ringing", Prefs.getBool(this, "vib", true))
        chk(3, "Save calls to phone call log", Prefs.getBool(this, "savelog", true))
        m.menu.add(0, 4, 0, "Default ring delay…")
        m.menu.add(0, 5, 0, "Auto-miss after…")
        m.menu.add(0, 6, 0, "Outgoing answers after…")
        m.menu.add(0, 7, 0, "Show over lock screen / other apps")
        m.menu.add(0, 8, 0, "Grant permissions")
        m.menu.add(0, 9, 0, "About")
        m.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> Prefs.putBool(this, "ring", !it.isChecked)
                2 -> Prefs.putBool(this, "vib", !it.isChecked)
                3 -> Prefs.putBool(this, "savelog", !it.isChecked)
                4 -> pick("Default ring delay", arrayOf("Now", "5 seconds", "15 seconds", "30 seconds", "1 minute", "5 minutes"), intArrayOf(0, 5, 15, 30, 60, 300), delay) { v -> delay = v; Prefs.putInt(this, "delay", v); refresh() }
                5 -> pick("Auto-miss after", arrayOf("20 seconds", "30 seconds", "45 seconds", "60 seconds"), intArrayOf(20, 30, 45, 60), Prefs.getInt(this, "timeout", 45)) { v -> Prefs.putInt(this, "timeout", v) }
                6 -> pick("Outgoing call is answered after", arrayOf("3 seconds", "6 seconds", "10 seconds", "15 seconds"), intArrayOf(3, 6, 10, 15), Prefs.getInt(this, "outdelay", 6)) { v -> Prefs.putInt(this, "outdelay", v) }
                7 -> {
                    if (Settings.canDrawOverlays(this)) Toast.makeText(this, "Already allowed", Toast.LENGTH_SHORT).show()
                    else startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName)))
                }
                8 -> {
                    val need = arrayListOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG)
                    if (Build.VERSION.SDK_INT >= 33) need.add(Manifest.permission.POST_NOTIFICATIONS)
                    requestPermissions(need.toTypedArray(), 1)
                }
                9 -> AlertDialog.Builder(this, DARK).setTitle("Call Simulator").setMessage("Fake incoming and outgoing calls with your real ringtone. Calls are saved to your phone's call log.").setPositiveButton("OK", null).show()
            }
            true
        }
        m.show()
    }

    private fun pick(t: String, labels: Array<String>, values: IntArray, cur: Int, save: (Int) -> Unit) {
        AlertDialog.Builder(this, DARK).setTitle(t).setSingleChoiceItems(labels, values.indexOf(cur)) { d, i -> save(values[i]); d.dismiss() }.show()
    }

    // ================= SCHEDULING =================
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
        if (delay == 0) {   // INSTANT: no alarm, ring + show the call screen right now
            startForegroundService(Intent(this, RingService::class.java).putExtras(extras))
            startActivity(Intent(this, CallActivity::class.java).putExtras(extras))
            return
        }
        val at = System.currentTimeMillis() + delay * 1000L
        val fire = PendingIntent.getBroadcast(this, 0, Intent(this, CallReceiver::class.java).putExtras(extras), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val show = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val am = getSystemService(AlarmManager::class.java)
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                try { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + packageName))) } catch (e: Throwable) {}
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
            } else am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), fire)
        } catch (e: SecurityException) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire) }
        pending = fire; endAt = at; h.post(tick)
    }
}
