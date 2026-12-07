package com.alya.gamespace

import android.content.Context

object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("gamespace", Context.MODE_PRIVATE)
    fun games(c: Context): Set<String> = p(c).getStringSet("games", emptySet())!!.toSet()
    fun setGames(c: Context, s: Set<String>) = p(c).edit().putStringSet("games", s).apply()
    fun strSet(c: Context, k: String): Set<String> = p(c).getStringSet(k, emptySet())!!.toSet()
    fun setStrSet(c: Context, k: String, s: Set<String>) = p(c).edit().putStringSet(k, s).apply()
    fun long(c: Context, k: String, d: Long) = p(c).getLong(k, d)
    fun setLong(c: Context, k: String, v: Long) = p(c).edit().putLong(k, v).apply()
    fun int(c: Context, k: String, d: Int) = p(c).getInt(k, d)
    fun setInt(c: Context, k: String, v: Int) = p(c).edit().putInt(k, v).apply()
    fun bool(c: Context, k: String, d: Boolean) = p(c).getBoolean(k, d)
    fun setBool(c: Context, k: String, v: Boolean) = p(c).edit().putBoolean(k, v).apply()
    fun str(c: Context, k: String, d: String = ""): String = p(c).getString(k, d) ?: d
    fun setStr(c: Context, k: String, v: String) = p(c).edit().putString(k, v).apply()
    fun autoMode(c: Context) = int(c, "auto", 2)

    /** Semua entri (untuk cadangan pengaturan). */
    fun allEntries(c: Context): Map<String, Any?> = p(c).all

    private fun sameKind(a: Any, b: Any): Boolean =
        (a is Set<*> && b is Set<*>) || (a !is Set<*> && b !is Set<*> && a.javaClass == b.javaClass)

    /** Pulihkan entri dari cadangan. Kunci yang sudah ada dengan tipe berbeda dilewati (mencegah crash saat dibaca). Mengembalikan jumlah yang diterapkan. */
    fun applyEntries(c: Context, m: Map<String, Any>): Int {
        val cur = p(c).all
        val e = p(c).edit()
        var n = 0
        for ((k, v) in m) {
            val old = cur[k]
            if (old != null && !sameKind(old, v)) continue
            when (v) {
                is Boolean -> e.putBoolean(k, v)
                is Int -> e.putInt(k, v)
                is Long -> e.putLong(k, v)
                is Float -> e.putFloat(k, v)
                is String -> e.putString(k, v)
                is Set<*> -> e.putStringSet(k, v.filterIsInstance<String>().toSet())
                else -> continue
            }
            n++
        }
        e.apply()
        return n
    }
}
