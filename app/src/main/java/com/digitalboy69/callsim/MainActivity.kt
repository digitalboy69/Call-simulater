package com.digitalboy69.callsim

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private var delay = 5
    private val chips = mutableListOf<Pair<TextView, Int>>()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF2B1055.toInt(), 0xFF0E0B1F.toInt()))
            setPadding(dp(24), dp(64), dp(24), dp(32))
        }
        scroll.isFillViewport = true
        scroll.addView(root)

        root.addView(txt("Call Simulator", 32f, Color.WHITE, true).apply { gravity = Gravity.START })
        root.addView(txt("Schedule a fake call. Lock your phone — it will ring.", 14f, 0xFFB9B3D9.toInt()).apply { gravity = Gravity.START; setPadding(0, dp(4), 0, dp(24)) })

        val name = field("Caller name", "Mom", InputType.TYPE_CLASS_TEXT)
        val num = field("Phone number", "+1 555 010 2211", InputType.TYPE_CLASS_PHONE)
        root.addView(name); root.addView(num)

        root.addView(txt("Quick contacts", 13f, 0xFFB9B3D9.toInt()).apply { gravity = Gravity.START; setPadding(0, dp(18), 0, dp(8)) })
        val presets = LinearLayout(this)
        listOf("Mom" to "+1 555 010 2211", "Boss" to "+1 555 010 9087", "Unknown" to "+1 800 555 0199").forEach { (n, p) ->
            presets.addView(chip(n, false) { name.setText(n); num.setText(p) })
        }
        root.addView(presets)

        root.addView(txt("Ring in", 13f, 0xFFB9B3D9.toInt()).apply { gravity = Gravity.START; setPadding(0, dp(18), 0, dp(8)) })
        val delays = LinearLayout(this)
        listOf("Now" to 0, "5s" to 5, "15s" to 15, "30s" to 30, "1m" to 60, "5m" to 300).forEach { (l, v) ->
            val c = chip(l, v == delay) { delay = v; refresh() }
            chips.add(c to v); delays.addView(c)
        }
        root.addView(HorizontalScrollView(this).apply { addView(delays) })

        val go = txt("Schedule call", 18f, Color.WHITE, true).apply {
            setPadding(0, dp(18), 0, dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFF8B5CF6.toInt(), 0xFFEC4899.toInt())).apply { cornerRadius = dp(20).toFloat() }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(32) }
            setOnClickListener { schedule(name.text.toString().ifBlank { "Unknown" }, num.text.toString()) }
        }
        root.addView(go)
        setContentView(scroll)
    }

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

    private fun refresh() { chips.forEach { (c, v) -> style(c, v == delay) } }

    private fun schedule(name: String, num: String) {
        val at = System.currentTimeMillis() + maxOf(delay, 1) * 1000L
        val fire = PendingIntent.getBroadcast(this, 0,
            Intent(this, CallReceiver::class.java).putExtra("name", name).putExtra("num", num),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val show = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        getSystemService(AlarmManager::class.java).setAlarmClock(AlarmManager.AlarmClockInfo(at, show), fire)
        Toast.makeText(this, name + " will call in " + (if (delay == 0) "1s" else chips.first { it.second == delay }.first.text) + ". You can lock your phone now.", Toast.LENGTH_LONG).show()
    }
}
