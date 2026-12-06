package com.digitalboy69.callsim

import android.app.Activity
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.CallLog
import android.widget.Toast

fun Bundle?.intOr(k: String, d: Int): Int = this?.get(k)?.toString()?.trim()?.toIntOrNull() ?: d

/** Single entry point used by the UI and by automation apps. type = receive | dial | missed */
object Fake {
    const val IN = "com.digitalboy69.callsim.INCOMING"
    const val OUT = "com.digitalboy69.callsim.OUTGOING"
    const val MISS = "com.digitalboy69.callsim.MISSED"

    private fun bundle(name: String, num: String, label: String, mode: String, extra: Bundle?): Bundle {
        val b = Bundle()
        extra?.let { b.putAll(it) }
        b.putString("name", name); b.putString("num", num); b.putString("label", label); b.putString("mode", mode)
        return b
    }

    fun start(c: Context, name: String, num: String, label: String, type: String, delay: Int, extra: Bundle? = null) {
        if (type == "missed") {
            if (delay <= 0) missed(c, name, num) else schedule(c, bundle(name, num, label, "missed", extra), delay)
            return
        }
        val ex = bundle(name, num, label, if (type == "dial") "out" else "in", extra)
        when {
            delay > 0 -> schedule(c, ex, delay)
            c is Activity -> fire(c, ex)
            else -> schedule(c, ex, 1)   // background automation: an exact alarm is what lets Android show a call screen
        }
    }

    private fun fire(a: Activity, ex: Bundle) {
        try { if (ex.getString("mode") != "out") a.startForegroundService(Intent(a, RingService::class.java).putExtras(ex)) } catch (e: Throwable) {}
        a.startActivity(Intent(a, CallActivity::class.java).putExtras(ex))
    }

    private fun schedule(c: Context, ex: Bundle, delay: Int) {
        val at = System.currentTimeMillis() + delay * 1000L
        val fire = PendingIntent.getBroadcast(c, (at % 100000).toInt(), Intent(c, CallReceiver::class.java).putExtras(ex),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val show = PendingIntent.getActivity(c, 1, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val am = c.getSystemService(AlarmManager::class.java)
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
            else am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), fire)
        } catch (e: SecurityException) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire) }
        if (c is Activity) Toast.makeText(c, "Call in " + delay + "s", Toast.LENGTH_SHORT).show()
    }

    fun missed(c: Context, name: String, num: String) {
        CallLogStore.write(c, name, num, CallLog.Calls.MISSED_TYPE, System.currentTimeMillis(), 0)
        try {
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("missed", "Missed calls", NotificationManager.IMPORTANCE_DEFAULT))
            nm.notify((System.currentTimeMillis() % 100000).toInt() + 10, Notification.Builder(c, "missed")
                .setSmallIcon(android.R.drawable.sym_call_missed)
                .setContentTitle("Missed call").setContentText(name.ifBlank { num }).setAutoCancel(true).build())
        } catch (e: Throwable) {}
    }
}

class CallReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.getStringExtra("mode") == "missed") { Fake.missed(c, i.getStringExtra("name") ?: "", i.getStringExtra("num") ?: ""); return }
        try { c.startForegroundService(Intent(c, RingService::class.java).putExtras(i)) } catch (e: Throwable) {}
    }
}

/** Tasker / MacroDroid entry. Extras: number, name, label, type, delay, ring_for, answer_after, talk_for */
class AutoReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (!Prefs.getBool(c, "auto", true)) return
        val ex = i.extras ?: Bundle()
        fun s(k: String) = ex.get(k)?.toString()?.trim().orEmpty()
        val num = s("number").ifEmpty { s("num") }
        val saved = Contacts.find(Contacts.load(c), num)
        val name = s("name").ifEmpty { saved?.name ?: num.ifEmpty { "Unknown" } }
        val label = s("label").ifEmpty { saved?.label ?: "" }
        val t = s("type").lowercase().ifEmpty { when (i.action) { Fake.OUT -> "dial"; Fake.MISS -> "missed"; else -> "receive" } }
        val type = if (t.startsWith("d") || t.startsWith("o")) "dial" else if (t.startsWith("m")) "missed" else "receive"
        val rest = Bundle()
        listOf("ring_for", "answer_after", "talk_for").forEach { k -> if (s(k).isNotEmpty()) rest.putString(k, s(k)) }
        Fake.start(c, name, num, label, type, s("delay").toIntOrNull() ?: 0, rest)
    }
}
