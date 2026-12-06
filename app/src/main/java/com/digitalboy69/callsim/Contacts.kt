package com.digitalboy69.callsim

import android.content.Context
import android.graphics.drawable.GradientDrawable
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

data class Contact(val name: String, val num: String, val label: String, val fav: Boolean = false)

object Contacts {
    private const val K = "contacts.v1"
    private val PAL = arrayOf(
        intArrayOf(0xFF7F5AF0.toInt(), 0xFFEC4899.toInt()), intArrayOf(0xFF2CB1BC.toInt(), 0xFF3A6EA5.toInt()),
        intArrayOf(0xFFF59E0B.toInt(), 0xFFEF4444.toInt()), intArrayOf(0xFF34D399.toInt(), 0xFF0EA5E9.toInt()),
        intArrayOf(0xFF8B5CF6.toInt(), 0xFF3B82F6.toInt()), intArrayOf(0xFFF472B6.toInt(), 0xFFF59E0B.toInt())
    )

    fun load(c: Context): MutableList<Contact> {
        val raw = c.getSharedPreferences("callsim", Context.MODE_PRIVATE).getString(K, null)
        val out = mutableListOf<Contact>()
        if (raw == null) {
            out.add(Contact("Amma 💖", "+91 63016 29393", "Mobile", true))
            out.add(Contact("Boss", "+1 555 010 9087", "Work"))
            out.add(Contact("Unknown", "+1 800 555 0199", "Spam Risk"))
            save(c, out); return out
        }
        val a = JSONArray(raw)
        for (i in 0 until a.length()) { val o = a.getJSONObject(i); out.add(Contact(o.getString("n"), o.getString("p"), o.optString("l"), o.optBoolean("f"))) }
        return out
    }

    fun save(c: Context, l: List<Contact>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("n", it.name).put("p", it.num).put("l", it.label).put("f", it.fav)) }
        c.getSharedPreferences("callsim", Context.MODE_PRIVATE).edit().putString(K, a.toString()).apply()
    }

    private fun digits(s: String) = s.filter { it.isDigit() }.takeLast(10)
    fun find(l: List<Contact>, num: String): Contact? { val d = digits(num); return if (d.isEmpty()) null else l.firstOrNull { digits(it.num) == d } }

    fun initial(n: String): String {
        val t = n.trim()
        if (t.isEmpty()) return "?"
        val w = t.split(" ").filter { it.isNotEmpty() && Character.isLetter(it.codePointAt(0)) }.take(2)
        if (w.isEmpty()) return String(Character.toChars(t.codePointAt(0)))
        return w.joinToString("") { String(Character.toChars(it.codePointAt(0))).uppercase() }
    }

    fun avatar(n: String) = GradientDrawable(GradientDrawable.Orientation.TL_BR, PAL[abs(n.hashCode()) % PAL.size]).apply { shape = GradientDrawable.OVAL }
}
