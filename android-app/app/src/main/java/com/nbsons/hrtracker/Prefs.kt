package com.nbsons.hrtracker

import android.content.Context

object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("nbsons", Context.MODE_PRIVATE)

    fun get(c: Context, k: String, d: String = ""): String = p(c).getString(k, d) ?: d
    fun set(c: Context, k: String, v: String) = p(c).edit().putString(k, v).apply()

    fun getInt(c: Context, k: String, d: Int): Int = p(c).getInt(k, d)
    fun setInt(c: Context, k: String, v: Int) = p(c).edit().putInt(k, v).apply()

    fun getBool(c: Context, k: String, d: Boolean): Boolean = p(c).getBoolean(k, d)
    fun setBool(c: Context, k: String, v: Boolean) = p(c).edit().putBoolean(k, v).apply()

    fun clearSession(c: Context) {
        p(c).edit().remove("token").remove("tracking").remove("last_sent").apply()
    }
}
