package com.digitalboy69.callsim

import android.app.*
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.*

class RingService : Service() {
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private val h = Handler(Looper.getMainLooper())

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == "STOP") { shutdown(); return START_NOT_STICKY }
        val extras = i?.extras
        val name = extras?.getString("name") ?: "Unknown"

        val nm = getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel("calls", "Incoming calls", NotificationManager.IMPORTANCE_HIGH)
        ch.setSound(null, null)
        nm.createNotificationChannel(ch)

        val open = Intent(this, CallActivity::class.java)
            .putExtra("name", name)
            .putExtra("num", extras?.getString("num") ?: "")
            .putExtra("label", extras?.getString("label") ?: "")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        val n = Notification.Builder(this, "calls")
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(name).setContentText("Incoming call")
            .setCategory(Notification.CATEGORY_CALL)
            .setOngoing(true).setContentIntent(pi)
            .setFullScreenIntent(pi, true)
            .build()
        startForeground(1, n)

        try {
            ringtone = RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                isLooping = true
                play()
            }
        } catch (e: Throwable) {}
        try {
            vibrator = getSystemService(Vibrator::class.java)
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 600), 0))
        } catch (e: Throwable) {}
        h.postDelayed({ shutdown() }, 45000)
        return START_NOT_STICKY
    }

    private fun shutdown() {
        h.removeCallbacksAndMessages(null)
        try { ringtone?.stop(); vibrator?.cancel() } catch (e: Throwable) {}
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() { try { ringtone?.stop(); vibrator?.cancel() } catch (e: Throwable) {}; super.onDestroy() }
}
