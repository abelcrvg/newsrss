package com.abelcrvg.newsrss.data.source

import android.content.Context

/** Last successful refresh per source, shared by the UI and the background worker. */
class RefreshStateStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun shouldRefresh(sourceId: String, intervalMinutes: Long, now: Long = System.currentTimeMillis()): Boolean {
        val last = prefs.getLong("source:$sourceId", 0L)
        val intervalMs = intervalMinutes.coerceIn(MIN_MINUTES, MAX_MINUTES) * 60_000L
        return last == 0L || now - last >= intervalMs
    }

    fun markRefreshed(sourceId: String) {
        prefs.edit().putLong("source:$sourceId", System.currentTimeMillis()).apply()
    }

    private companion object {
        const val PREFS = "newsrss_refresh_state"
        const val MIN_MINUTES = 5L
        const val MAX_MINUTES = 120L
    }
}
