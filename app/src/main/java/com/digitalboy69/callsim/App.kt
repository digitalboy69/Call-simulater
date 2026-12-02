package com.digitalboy69.callsim

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import java.io.File

class App : Application() {
    private var cb: Any? = null

    override fun onCreate() {
        super.onCreate()
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try { File(filesDir, "crash.txt").writeText(Log.getStackTraceString(e)) } catch (x: Throwable) {}
            old?.uncaughtException(t, e)
        }
        startWatcher()
    }

    /** Listens for a REAL incoming call (needs READ_PHONE_STATE). Safe to call many times. */
    @Suppress("DEPRECATION")
    fun startWatcher() {
        if (cb != null || checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) return
        val tm = getSystemService(TelephonyManager::class.java) ?: return
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                val c = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) { if (state == TelephonyManager.CALL_STATE_RINGING) onRealCall() }
                }
                tm.registerTelephonyCallback(mainExecutor, c); cb = c
            } else {
                val l = object : PhoneStateListener() {
                    override fun onCallStateChanged(state: Int, n: String?) { if (state == TelephonyManager.CALL_STATE_RINGING) onRealCall() }
                }
                tm.listen(l, PhoneStateListener.LISTEN_CALL_STATE); cb = l
            }
        } catch (e: Throwable) {}
    }

    private fun onRealCall() {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            // Notification id 1 = our fake call is ringing right now -> silence it
            if (nm.activeNotifications.any { it.id == 1 }) startService(Intent(this, RingService::class.java).setAction("MUTE"))
        } catch (e: Throwable) {}
        // Then give a vibration alert instead of ringing
        Handler(Looper.getMainLooper()).postDelayed({
            try { getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 350, 200, 350, 200, 350), -1)) } catch (e: Throwable) {}
        }, 450)
    }
}

object CrashLog {
    fun show(a: Activity) {
        val f = File(a.filesDir, "crash.txt")
        if (!f.exists()) return
        val t = f.readText(); f.delete()
        AlertDialog.Builder(a).setTitle("Last crash (send this to Claude)").setMessage(t.take(1800))
            .setPositiveButton("OK", null)
            .setNeutralButton("Copy") { _, _ ->
                a.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("crash", t))
            }.show()
    }
}
