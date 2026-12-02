package com.digitalboy69.callsim

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private var delay = 5
    private var outgoing = false
    private val delayChips = mutableListOf<Pair<TextView, Int>>()
    private val modeChips = mutableListOf<Pair<TextView, Boolean>>()
    private lateinit var go: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        val scroll = ScrollView(this).apply { isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF2B1055.toInt(), 0xFF0E0B1F.toInt()))
            setPadding(dp(24), dp(64), dp(24), dp(32))
        }
        scroll.addView(root)

        root.addView(txt("Call Simulator", 32f, Color.WHITE, true).apply { gravity = Gravity.START })
        root.addView(sub("Fake an incoming or outgoing call. Lock your phone, it will ring.", 4, 20))

        val modes = LinearLayout(this)
        listOf("Incoming call" to false, "Outgoing call" to true).forEach { (l, v) ->
            val c = chip(l, v == outgoing) { outgoing = v; refresh() }
            modeChips.add(c to v); modes.addView(c)
        }
        root.addView(modes)

        val name = field("Caller name (emojis ok)", "Mine🌏🐒", InputType.TYPE_CLASS_TEXT)
        val num = field("Phone number", "+91 63016 29393", InputType.TYPE_CLASS_PHONE)
        val label = field("Label shown on incoming", "Kerala Mobile Telephony", InputType.TYPE_CLASS_TEXT)
        root.addView(name); root.addView(num); root.addView(label)

        root.addView(sub("Quick contacts", 18, 8))
        val presets = LinearLayout(this)
        listOf(Triple("Amma 💖", "+91 63016 29393", "Mobile"), Triple("Boss", "+1 555 010 9087", "Work"), Triple("Unknown", "+1 800 555 0199", "Spam Risk")).forEach { (n, p, l) ->
            presets.addView(chip(n.substringBefore(" "), false) { name.setText(n); num.setText(p); label.setText(l) })
        }
        root.addView(presets)

        root.addView(sub("Ring in (incoming only)", 18, 8))
        val delays = LinearLayout(this)
        listOf("Now" to 0, "5s" to 5, "15s" to 15, "30s" to 30, "1m" to 60, "5m" to 300).forEach { (l, v) ->
            val c = chip(l, v == delay) { delay = v; refresh() }
            delayChips.add(c to v); delays.addView(c)
        }
        root.addView(HorizontalScrollView(this).apply { addView(delays) })

        go = txt("Schedule call", 18f, Color.WHITE, true).apply {
            setPadding(0, dp(18), 0, dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFF8B5CF6.toInt(), 0xFFEC4899.toInt())).apply { cornerRadius = dp(20).toFloat() }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(32) }
            setOnClickListener { start(name.text.toString().ifBlank { "Unknown" }, num.text.toString(), label.text.toString()) }
        }
        root.addView(go)
        setContentView(scroll)
        CrashLog.show(this)
        refresh()
    }

    private fun sub(t: String, top: Int, bottom: Int) = txt(t, 13f, 0xFFB9B3D9.toInt()).apply { gravity = Gravity.START; setPadding(0, dp(top), 0, dp(bottom)) }

    private fun field(hint: String, value: String, type: Int) = EditText(this).apply {
        setText(value); setHint(hint); inputType = type; setTextColor(Color.WHITE); setHintTextColor(0xFF7B7699.toInt()); textSize = 18f
        setBackgroundColor(Color.TRANSPARENT); setPadding(0, dp(12), 0, dp(12))
    }

    private fun chip(label: String, on: Boolean, click: () -> Unit) = TextView(this).apply {
        text = label; textSize = 14f; gravity = Gravity.CENTER
        setPadding(dp(16), dp(9), dp(16), dp(9))
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) }
        style(this, on); setOnClickListener { click() }
    }

    private fun style(v: TextView, on: Boolean) {
        v.setTextColor(if (on) 0xFF1B1340.toInt() else Color.WHITE)
        v.background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(if (on) Color.WHITE else 0x26FFFFFF) }
    }

    private fun refresh() {
        delayChips.forEach { (c, v) -> style(c, v == delay) }
        modeChips.forEach { (c, v) -> style(c, v == outgoing) }
        go.text = if (outgoing) "Start outgoing call" else "Schedule call"
    }

    private fun start(name: String, num: String, label: String) {
        val extras = Intent().putExtra("name", name).putExtra("num", num).putExtra("label", label)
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
                // Ask for the "Alarms & reminders" permission, then use a softer alarm meanwhile
                try { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + packageName))) } catch (e: Throwable) {}
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
            } else {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), fire)
            }
            Toast.makeText(this, "Call scheduled. You can lock your phone now.", Toast.LENGTH_LONG).show()
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
            Toast.makeText(this, "Scheduled (may be a few seconds late). Allow Alarms & reminders for exact timing.", Toast.LENGTH_LONG).show()
        }
    }
}
