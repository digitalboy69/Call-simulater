package com.digitalboy69.callsim

import android.Manifest
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.CallLog.Calls

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("callsim", Context.MODE_PRIVATE)
    fun getInt(c: Context, k: String, d: Int) = sp(c).getInt(k, d)
    fun putInt(c: Context, k: String, v: Int) = sp(c).edit().putInt(k, v).apply()
    fun getBool(c: Context, k: String, d: Boolean) = sp(c).getBoolean(k, d)
    fun putBool(c: Context, k: String, v: Boolean) = sp(c).edit().putBoolean(k, v).apply()
}

data class LogEntry(val id: Long, val name: String, val num: String, val type: Int, val date: Long, val dur: Long, val geo: String)

/** Reads and writes the phone's REAL call log. */
object CallLogStore {
    fun can(c: Context, p: String) = c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    fun write(c: Context, name: String, num: String, type: Int, date: Long, dur: Int) {
        if (!Prefs.getBool(c, "savelog", true) || !can(c, Manifest.permission.WRITE_CALL_LOG)) return
        try {
            val v = ContentValues()
            v.put(Calls.NUMBER, num); v.put(Calls.TYPE, type); v.put(Calls.DATE, date); v.put(Calls.DURATION, dur)
            v.put(Calls.CACHED_NAME, name)
            v.put(Calls.NEW, if (type == Calls.MISSED_TYPE) 1 else 0)
            v.put(Calls.IS_READ, if (type == Calls.MISSED_TYPE) 0 else 1)
            c.contentResolver.insert(Calls.CONTENT_URI, v)
        } catch (e: Throwable) {}
    }

    fun read(c: Context, limit: Int = 150): List<LogEntry> {
        val out = mutableListOf<LogEntry>()
        if (!can(c, Manifest.permission.READ_CALL_LOG)) return out
        try {
            val args = Bundle().apply {
                putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(Calls.DATE))
                putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
                putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
            }
            c.contentResolver.query(Calls.CONTENT_URI,
                arrayOf(Calls._ID, Calls.NUMBER, Calls.CACHED_NAME, Calls.TYPE, Calls.DATE, Calls.DURATION, Calls.GEOCODED_LOCATION), args, null)?.use { q ->
                while (q.moveToNext()) out.add(LogEntry(q.getLong(0), q.getString(2) ?: "", q.getString(1) ?: "", q.getInt(3), q.getLong(4), q.getLong(5), q.getString(6) ?: ""))
            }
        } catch (e: Throwable) {}
        return out
    }

    fun delete(c: Context, id: Long) {
        try { c.contentResolver.delete(Calls.CONTENT_URI, "_id=?", arrayOf(id.toString())) } catch (e: Throwable) {}
    }
}
