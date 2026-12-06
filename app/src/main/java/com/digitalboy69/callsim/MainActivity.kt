package com.digitalboy69.callsim

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CallLog
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val GRAY = 0xFF8E8E8E.toInt()
    private val LAV = 0xFFCDB8F5.toInt()
    private val GREEN = 0xFF2EDC70.toInt()
    private val INK = 0xFF381E72.toInt()
    private val RED = 0xFFE5534B.toInt()
    private val DARK = android.R.style.Theme_Material_Dialog_Alert
    private var page = 0
    private var logTab = 0
    private var sheetOpen = false
    private var selecting = false
    private val picked = HashSet<Long>()
    private val typed = StringBuilder()
    private var contacts = mutableListOf<Contact>()
    private var tone: ToneGenerator? = null

    private lateinit var title: TextView
    private lateinit var selBtn: ImageView
    private lateinit var body: LinearLayout
    private lateinit var dialView: LinearLayout
    private lateinit var contactsView: LinearLayout
    private lateinit var favView: LinearLayout
    private lateinit var logList: LinearLayout
    private lateinit var contactsList: LinearLayout
    private lateinit var favList: LinearLayout
    private lateinit var fab: ImageView
    private lateinit var sheet: LinearLayout
    private lateinit var numView: TextView
    private val navItems = mutableListOf<Pair<ImageView, TextView>>()
    private val logTabs = mutableListOf<Pair<TextView, View>>()

    private fun rr(color: Int, r: Int) = GradientDrawable().apply { cornerRadius = dp(r).toFloat(); setColor(color) }
    private fun cell(v: View) = LinearLayout(this).apply { gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(0, -2, 1f); addView(v) }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun pad(v: View, p: Int) = v.setPadding(dp(p), dp(p), dp(p), dp(p))

    private fun pressFx(v: View) {
        v.setOnTouchListener { x, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> x.animate().scaleX(0.9f).scaleY(0.9f).setDuration(70).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> x.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
            }
            false
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        askPermissions()
        contacts = Contacts.load(this)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK) }
        title = txt("Dial", 42f, Color.WHITE).apply { gravity = Gravity.START; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        selBtn = icon(R.drawable.ic_check_box, 52, Color.WHITE).apply { pad(this, 16); setOnClickListener { selectClick() } }
        val more = icon(R.drawable.ic_more, 52, Color.WHITE).apply { pad(this, 14); setOnClickListener { menu(it) } }
        root.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(22), dp(40), dp(6), dp(10))
            addView(title); addView(selBtn); addView(more)
        })
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        root.addView(body)
        buildDial(); buildContacts(); buildFav()

        val nav = LinearLayout(this).apply { setPadding(0, dp(4), 0, dp(20)); setBackgroundColor(Color.BLACK) }
        listOf(R.drawable.ic_call to "Dial", R.drawable.ic_people to "Contacts", R.drawable.ic_star to "Favorites").forEachIndexed { i, (r, l) ->
            val ic = icon(r, 26, GRAY); val tv = txt(l, 14f, GRAY).apply { setPadding(0, dp(4), 0, 0) }
            nav.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f); setPadding(0, dp(10), 0, dp(4))
                addView(ic); addView(tv); setOnClickListener { setPage(i) }
            })
            navItems.add(ic to tv)
        }
        root.addView(View(this).apply { setBackgroundColor(0xFF1E1E1E.toInt()); layoutParams = LinearLayout.LayoutParams(-1, dp(1)) }, root.childCount - 0)
        root.addView(nav)
        setContentView(root)
        setPage(0)
        CrashLog.show(this)
    }

    private fun askPermissions() {
        val need = arrayListOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG)
        if (Build.VERSION.SDK_INT >= 33) need.add(Manifest.permission.POST_NOTIFICATIONS)
        requestPermissions(need.toTypedArray(), 1)
    }

    override fun onResume() { super.onResume(); (application as App).startWatcher(); if (page == 0) renderLog() }
    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, r: IntArray) { (application as App).startWatcher(); if (page == 0) renderLog() }
    override fun onDestroy() { tone?.release(); super.onDestroy() }
    override fun onBackPressed() { if (sheetOpen) closeSheet() else super.onBackPressed() }

    private fun setPage(p: Int) {
        page = p; if (p != 0) { closeSheet(); selecting = false }
        body.removeAllViews()
        body.addView(when (p) { 0 -> dialView; 1 -> contactsView; else -> favView })
        title.text = when (p) { 0 -> "Dial"; 1 -> "Contacts"; else -> "Favorites" }
        selBtn.visibility = if (p == 0) View.VISIBLE else View.GONE
        navItems.forEachIndexed { i, (ic, tv) -> val c = if (i == p) LAV else GRAY; ic.setColorFilter(c); tv.setTextColor(c) }
        if (p == 0) renderLog() else renderContacts()
        body.alpha = 0f; body.animate().alpha(1f).setDuration(180).start()
    }

    // ================= DIAL PAGE =================
    private fun buildDial() {
        dialView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tabRow = LinearLayout(this); val lineRow = LinearLayout(this)
        listOf("ALL", "MISSED").forEachIndexed { i, l ->
            val t = txt(l, 16f, Color.WHITE).apply { layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f); setOnClickListener { logTab = i; renderLog() } }
            val u = View(this).apply { layoutParams = LinearLayout.LayoutParams(0, dp(2), 1f) }
            tabRow.addView(t); lineRow.addView(u); logTabs.add(t to u)
        }
        dialView.addView(tabRow); dialView.addView(lineRow)
        logList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(40), 0, dp(90)) }
        dialView.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(logList); layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) })
        fab = icon(R.drawable.ic_dialpad, 56, INK).apply {
            pad(this, 16); background = oval(0xFFD0BCFF.toInt())
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = -dp(70); bottomMargin = dp(14) }
            setOnClickListener { openSheet() }
        }
        pressFx(fab)
        dialView.addView(fab)
        buildSheet(); dialView.addView(sheet)
    }

    private fun buildSheet() {
        val r = dp(28).toFloat()
        sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
            background = GradientDrawable().apply { setColor(0xFF050505.toInt()); setStroke(dp(1), 0xFF2C2C2C.toInt()); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) }
        }
        var y0 = 0f
        val handle = View(this).apply { background = rr(0xFFDADADA.toInt(), 2); layoutParams = LinearLayout.LayoutParams(dp(39), dp(4)) }
        sheet.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, dp(18), 0, dp(10)); addView(handle)
            setOnTouchListener { _, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> y0 = e.rawY
                    MotionEvent.ACTION_UP -> if (e.rawY - y0 > dp(40)) closeSheet()
                }
                true
            }
        })
        numView = txt("", 34f, Color.WHITE).apply { visibility = View.GONE; maxLines = 1; typeface = Typeface.create("sans-serif-light", Typeface.NORMAL); layoutParams = LinearLayout.LayoutParams(-1, dp(52)) }
        sheet.addView(numView)

        val rows = listOf(
            listOf("1" to "", "2" to "ABC", "3" to "DEF"), listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
            listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"), listOf("*" to "", "0" to "+", "#" to ""))
        rows.forEach { r2 ->
            val row = LinearLayout(this).apply { setPadding(dp(20), 0, dp(20), 0) }
            r2.forEach { (d, s) -> row.addView(key(d, s)) }
            sheet.addView(row, LinearLayout.LayoutParams(-1, dp(60)))
        }

        val menuBtn = icon(R.drawable.ic_menu, 30, Color.WHITE).apply { setOnClickListener { menu(it) } }
        val call = ImageView(this).apply {
            setImageResource(R.drawable.ic_call); setColorFilter(Color.WHITE); pad(this, 16); background = oval(GREEN)
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
            setOnClickListener { dial(false) }                       // tap  = dial
            setOnLongClickListener { dial(true); true }              // hold = receive call
        }
        pressFx(call)
        val back = icon(R.drawable.ic_backspace, 30, GRAY).apply {
            setOnClickListener { if (typed.isNotEmpty()) { typed.setLength(typed.length - 1); updateNum() } }
            setOnLongClickListener { typed.setLength(0); updateNum(); true }
        }
        sheet.addView(LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; addView(cell(menuBtn)); addView(cell(call)); addView(cell(back)) }, LinearLayout.LayoutParams(-1, dp(104)))
    }

    private fun key(d: String, s: String): LinearLayout {
        val dv = txt(d, 32f, Color.WHITE).apply { typeface = Typeface.create("sans-serif-light", Typeface.NORMAL) }
        val sub: View = if (d == "1") icon(R.drawable.ic_voicemail, 16, GRAY).apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(2) }
        else txt(s, if (d == "0") 22f else 11f, GRAY).apply { letterSpacing = 0.05f }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
            addView(dv); addView(sub)
            setOnClickListener { press(d) }
            if (d == "0") setOnLongClickListener { press("+"); true }
            pressFx(this)
        }
    }

    private fun press(ch: String) {
        typed.append(ch); updateNum()
        performHapticFeedbackSafe()
        try {
            if (tone == null) tone = ToneGenerator(AudioManager.STREAM_DTMF, 70)
            val c = ch[0]
            if (c != '+') tone?.startTone(if (c in '0'..'9') c - '0' else if (c == '*') 10 else 11, 110)
        } catch (e: Throwable) {}
    }
    private fun performHapticFeedbackSafe() { try { window.decorView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } catch (e: Throwable) {} }

    private fun updateNum() { numView.text = typed.toString(); numView.visibility = if (typed.isEmpty()) View.GONE else View.VISIBLE }

    private fun openSheet() {
        if (sheetOpen) return
        sheetOpen = true; fab.visibility = View.GONE
        sheet.visibility = View.VISIBLE; sheet.alpha = 0f; sheet.translationY = dp(90).toFloat()
        sheet.animate().alpha(1f).translationY(0f).setDuration(240).start()
    }

    private fun closeSheet() {
        if (!sheetOpen) return
        sheetOpen = false
        sheet.animate().alpha(0f).translationY(dp(90).toFloat()).setDuration(180).withEndAction { sheet.visibility = View.GONE; fab.visibility = View.VISIBLE }.start()
    }

    private fun dial(receive: Boolean) {
        var n = typed.toString()
        if (n.isEmpty()) {
            n = getSharedPreferences("callsim", MODE_PRIVATE).getString("last", "") ?: ""
            if (n.isEmpty()) { toast("Enter a number"); return }
            typed.append(n); updateNum(); return
        }
        getSharedPreferences("callsim", MODE_PRIVATE).edit().putString("last", n).apply()
        val c = Contacts.find(contacts, n)
        Fake.start(this, c?.name ?: n, n, c?.label ?: "", if (receive) "receive" else "dial", if (receive) Prefs.getInt(this, "delay", 0) else 0)
    }

    // ---- call log list
    private fun selectClick() {
        if (!selecting) { selecting = true; picked.clear(); toast("Tap calls to select, tap the box again to delete") }
        else if (picked.isEmpty()) selecting = false
        else AlertDialog.Builder(this, DARK).setTitle("Delete " + picked.size + " call(s)?")
            .setPositiveButton("Delete") { _, _ -> picked.forEach { CallLogStore.delete(this, it) }; picked.clear(); selecting = false; renderLog() }
            .setNegativeButton("Cancel", null).show()
        selBtn.setColorFilter(if (selecting) LAV else Color.WHITE)
        renderLog()
    }

    private fun renderLog() {
        logTabs.forEachIndexed { i, (t, u) -> t.alpha = if (i == logTab) 1f else 0.75f; u.setBackgroundColor(if (i == logTab) LAV else 0x22FFFFFF) }
        logList.removeAllViews()
        if (!CallLogStore.can(this, Manifest.permission.READ_CALL_LOG)) {
            logList.addView(txt("Allow call log access to see and save your calls here.", 15f, GRAY).apply { setPadding(dp(30), dp(40), dp(30), dp(16)) })
            logList.addView(txt("Allow", 15f, INK, true).apply {
                background = rr(LAV, 20); setPadding(dp(28), dp(12), dp(28), dp(12))
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL }
                setOnClickListener { askPermissions() }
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
            CallLog.Calls.OUTGOING_TYPE -> icon(R.drawable.ic_call_made, 22, GRAY)
            CallLog.Calls.MISSED_TYPE -> icon(R.drawable.ic_call_missed, 22, RED)
            else -> View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)) }
        }
        (left.layoutParams as LinearLayout.LayoutParams).rightMargin = dp(17)
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(txt(if (named) e.name else e.num, 19f, if (missed) RED else Color.WHITE).apply { gravity = Gravity.START; maxLines = 1 })
            addView(txt(sub, 14f, 0xFF9A9A9A.toInt()).apply { gravity = Gravity.START; maxLines = 1; setPadding(0, dp(4), 0, 0) })
        }
        val time = txt(timeLabel(e.date), 15f, 0xFF9A9A9A.toInt()).apply { setPadding(dp(8), 0, dp(10), 0) }
        val inf = icon(R.drawable.ic_info, 26, GRAY).apply { setOnClickListener { showLog(e) } }
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(20), dp(13), dp(18), dp(13))
            setBackgroundColor(if (e.id in picked) 0x33CDB8F5 else 0)
            addView(left); addView(info); addView(time); addView(inf)
            setOnClickListener {
                if (selecting) { if (!picked.add(e.id)) picked.remove(e.id); renderLog() }
                else Fake.start(this@MainActivity, if (named) e.name else e.num, e.num, "", "dial", 0)      // tap  = dial
            }
            setOnLongClickListener {                                                                          // hold = receive call
                Fake.start(this@MainActivity, if (named) e.name else e.num, e.num, "", "receive", Prefs.getInt(this@MainActivity, "delay", 0)); true
            }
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
        if (CallLogStore.can(this, Manifest.permission.WRITE_CALL_LOG)) b.setNeutralButton("Delete") { _, _ -> CallLogStore.delete(this, e.id); renderLog() }
        b.show()
    }

    // ================= CONTACTS / FAVORITES =================
    private fun scrollList(list: LinearLayout) = ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(list); layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }

    private fun buildContacts() {
        contactsView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        contactsList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(20), 0, dp(90)) }
        contactsView.addView(scrollList(contactsList))
        val add = icon(R.drawable.ic_add, 56, INK).apply {
            pad(this, 16); background = oval(0xFFD0BCFF.toInt())
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = -dp(70); bottomMargin = dp(14) }
            setOnClickListener { addContact() }
        }
        contactsView.addView(add)
    }

    private fun buildFav() {
        favView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        favList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(20), 0, dp(20)) }
        favView.addView(scrollList(favList))
    }

    private fun renderContacts() {
        contactsList.removeAllViews(); favList.removeAllViews()
        contacts.forEachIndexed { i, c ->
            contactsList.addView(contactRow(i, c))
            if (c.fav) favList.addView(contactRow(i, c))
        }
        if (contacts.isEmpty()) contactsList.addView(txt("No contacts. Tap + to add one.", 15f, GRAY).apply { setPadding(0, dp(60), 0, 0) })
        if (favList.childCount == 0) favList.addView(txt("Star a contact to see it here.", 15f, GRAY).apply { setPadding(0, dp(60), 0, 0) })
    }

    private fun contactRow(i: Int, c: Contact): LinearLayout {
        val avatar = txt(Contacts.initial(c.name), 17f, Color.WHITE, true).apply { layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)); background = Contacts.avatar(c.name) }
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(16) }
            addView(txt(c.name, 18f, Color.WHITE).apply { gravity = Gravity.START; maxLines = 1 })
            addView(txt(c.num + (if (c.label.isNotBlank()) "   ·   " + c.label else ""), 14f, 0xFF9A9A9A.toInt()).apply { gravity = Gravity.START; maxLines = 1; setPadding(0, dp(3), 0, 0) })
        }
        val star = icon(R.drawable.ic_star, 44, if (c.fav) LAV else 0xFF4A4A4A.toInt()).apply {
            pad(this, 11); setOnClickListener { contacts[i] = c.copy(fav = !c.fav); Contacts.save(this@MainActivity, contacts); renderContacts() }
        }
        val del = icon(R.drawable.ic_delete, 44, GRAY).apply { pad(this, 11); setOnClickListener { confirmDelete(i) } }
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(20), dp(10), dp(8), dp(10))
            addView(avatar); addView(info); addView(star); addView(del)
            setOnClickListener { Fake.start(this@MainActivity, c.name, c.num, c.label, "dial", 0) }                                              // tap  = dial
            setOnLongClickListener { Fake.start(this@MainActivity, c.name, c.num, c.label, "receive", Prefs.getInt(this@MainActivity, "delay", 0)); true } // hold = receive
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
                if (name.isNotEmpty()) { contacts.add(Contact(name, p.text.toString().trim(), l.text.toString().trim())); Contacts.save(this, contacts); renderContacts() }
            }.setNegativeButton("Cancel", null).show()
    }

    private fun confirmDelete(i: Int) {
        AlertDialog.Builder(this, DARK).setTitle("Delete " + contacts[i].name + "?")
            .setPositiveButton("Delete") { _, _ -> contacts.removeAt(i); Contacts.save(this, contacts); renderContacts() }
            .setNegativeButton("Cancel", null).show()
    }

    // ================= 3-DOT MENU (control panel) =================
    private fun menu(anchor: View) {
        val m = PopupMenu(this, anchor)
        fun chk(id: Int, t: String, on: Boolean) { val mi = m.menu.add(0, id, 0, t); mi.isCheckable = true; mi.isChecked = on }
        m.menu.add(0, 10, 0, "Fake call…")
        chk(1, "Play ringtone", Prefs.getBool(this, "ring", true))
        chk(2, "Vibrate while ringing", Prefs.getBool(this, "vib", true))
        chk(3, "Save calls to phone call log", Prefs.getBool(this, "savelog", true))
        chk(4, "Allow automation (Tasker / MacroDroid)", Prefs.getBool(this, "auto", true))
        m.menu.add(0, 5, 0, "Receive delay (long-press)…")
        m.menu.add(0, 6, 0, "Auto-miss after…")
        m.menu.add(0, 7, 0, "Dialed call answered after…")
        m.menu.add(0, 8, 0, "Show over lock screen / apps")
        m.menu.add(0, 9, 0, "Grant permissions")
        m.menu.add(0, 11, 0, "Automation help")
        m.setOnMenuItemClickListener {
            when (it.itemId) {
                10 -> fakeDialog()
                1 -> Prefs.putBool(this, "ring", !it.isChecked)
                2 -> Prefs.putBool(this, "vib", !it.isChecked)
                3 -> Prefs.putBool(this, "savelog", !it.isChecked)
                4 -> Prefs.putBool(this, "auto", !it.isChecked)
                5 -> pick("Receive delay", arrayOf("Now", "5 seconds", "15 seconds", "30 seconds", "1 minute", "5 minutes"), intArrayOf(0, 5, 15, 30, 60, 300), Prefs.getInt(this, "delay", 0)) { v -> Prefs.putInt(this, "delay", v) }
                6 -> pick("Auto-miss after", arrayOf("20 seconds", "30 seconds", "45 seconds", "60 seconds"), intArrayOf(20, 30, 45, 60), Prefs.getInt(this, "timeout", 45)) { v -> Prefs.putInt(this, "timeout", v) }
                7 -> pick("Dialed call is answered after", arrayOf("3 seconds", "6 seconds", "10 seconds", "15 seconds"), intArrayOf(3, 6, 10, 15), Prefs.getInt(this, "outdelay", 6)) { v -> Prefs.putInt(this, "outdelay", v) }
                8 -> if (Settings.canDrawOverlays(this)) toast("Already allowed") else startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName)))
                9 -> askPermissions()
                11 -> autoHelp()
            }
            true
        }
        m.show()
    }

    private fun pick(t: String, labels: Array<String>, values: IntArray, cur: Int, save: (Int) -> Unit) {
        AlertDialog.Builder(this, DARK).setTitle(t).setSingleChoiceItems(labels, values.indexOf(cur)) { d, i -> save(values[i]); d.dismiss() }.show()
    }

    private fun fakeDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(8), dp(24), 0) }
        val num = EditText(this).apply { hint = "Mobile number"; inputType = InputType.TYPE_CLASS_PHONE; setText(typed.toString()) }
        val nm = EditText(this).apply { hint = "Name (optional)"; inputType = InputType.TYPE_CLASS_TEXT }
        val tm = EditText(this).apply { hint = "Timer in seconds (0 = now)"; inputType = InputType.TYPE_CLASS_NUMBER; setText("0") }
        val rg = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            listOf("Receive", "Dial", "Missed").forEachIndexed { i, t -> addView(RadioButton(context).apply { text = t; id = 100 + i; isChecked = i == 0 }) }
        }
        box.addView(num); box.addView(nm); box.addView(tm); box.addView(rg)
        AlertDialog.Builder(this, DARK).setTitle("Fake call").setView(box)
            .setPositiveButton("Start") { _, _ ->
                val n = num.text.toString().trim(); val c = Contacts.find(contacts, n)
                val name = nm.text.toString().trim().ifEmpty { c?.name ?: n.ifEmpty { "Unknown" } }
                val type = when (rg.checkedRadioButtonId - 100) { 1 -> "dial"; 2 -> "missed"; else -> "receive" }
                Fake.start(this, name, n, c?.label ?: "", type, tm.text.toString().toIntOrNull() ?: 0)
                if (page == 0) renderLog()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun autoHelp() {
        val text = "Send a BROADCAST intent (Tasker: Send Intent, Target = Broadcast Receiver. MacroDroid: Send Intent).\n\n" +
            "Package:  com.digitalboy69.callsim\nClass:  com.digitalboy69.callsim.AutoReceiver\n\n" +
            "Action:\n  com.digitalboy69.callsim.INCOMING  (receive call)\n  com.digitalboy69.callsim.OUTGOING  (dial)\n  com.digitalboy69.callsim.MISSED  (missed call)\n\n" +
            "Extras (all optional):\n  number  +919876543210\n  name  Mom\n  label  Mobile\n  type  receive | dial | missed\n  delay  seconds until it happens\n  ring_for  seconds before auto-miss\n  answer_after  seconds until a dialed call is answered\n  talk_for  auto hang-up after N seconds"
        AlertDialog.Builder(this, DARK).setTitle("Automation").setMessage(text).setPositiveButton("Close", null)
            .setNeutralButton("Copy") { _, _ -> getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("callsim", text)); toast("Copied") }.show()
    }
}
