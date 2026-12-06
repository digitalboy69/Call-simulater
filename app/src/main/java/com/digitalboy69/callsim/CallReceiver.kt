package com.digitalboy69.callsim

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Fired by the alarm when a scheduled fake call is due. */
class CallReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.getStringExtra("mode") == "missed") {
            Fake.missed(c, i.getStringExtra("name") ?: "", i.getStringExtra("num") ?: "")
            return
        }
        try { c.startForegroundService(Intent(c, RingService::class.java).putExtras(i)) } catch (e: Throwable) {}
    }
}
