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
    private var caller = "Unknown"
    private val h = Handler(Looper.getMainLooper())

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        when (i?.action) {
            "STOP" -> { shutdown(false); return START_NOT_STICKY }
            "MISS" -> { shutdown(true); return START_NOT_STICKY }
            "MUTE" -> { silence(); return START_NOT_STICKY }   // volume key: stop sound, keep screen
        }
        val extras = i?.extras
        caller = extras?.getString("name") ?: "Unknown"

        val nm = getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel("calls", "Incoming calls", NotificationManager.IMPORTANCE_HIGH)
        ch.setSound(null, null)
        nm.createNotificationChannel(ch)

        val open = Intent(this, CallActivity::class.java)
            .putExtra("name", caller)
            .putExtra("num", extras?.getString("num") ?: "")
            .putExtra("label", extras?.getString("label") ?: "")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        val n = Notification.Builder(this, "calls")
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(caller).setContentText("Incoming call")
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
        h.postDelayed({ shutdown(true) }, 45000)
        return START_NOT_STICKY
    }

    private fun silence() { try { ringtone?.stop(); vibrator?.cancel() } catch (e: Throwable) {} }

    private fun shutdown(missed: Boolean) {
        h.removeCallbacksAndMessages(null)
        silence()
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (missed) {
            try {
                val nm = getSystemService(NotificationManager::class.java)
                nm.createNotificationChannel(NotificationChannel("missed", "Missed calls", NotificationManager.IMPORTANCE_DEFAULT))
                nm.notify(2, Notification.Builder(this, "missed")
                    .setSmallIcon(android.R.drawable.sym_call_missed)
                    .setContentTitle("Missed call").setContentText(caller)
                    .setAutoCancel(true).build())
            } catch (e: Throwable) {}
        }
        stopSelf()
    }

    override fun onDestroy() { silence(); super.onDestroy() }
}
