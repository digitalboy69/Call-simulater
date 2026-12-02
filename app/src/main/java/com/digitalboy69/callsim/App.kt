package com.digitalboy69.callsim

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.util.Log
import java.io.File

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try { File(filesDir, "crash.txt").writeText(Log.getStackTraceString(e)) } catch (x: Throwable) {}
            old?.uncaughtException(t, e)
        }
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
