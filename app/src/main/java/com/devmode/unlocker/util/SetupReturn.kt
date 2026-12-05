package com.devmode.unlocker.util

import android.annotation.SuppressLint
import android.content.Context

/**
 * Remembers that the user left the app to turn on the accessibility service, so the service can
 * bring them back. It is saved to disk because some TV firmware closes the app in the meantime.
 */
object SetupReturn {
    private const val PREFS = "setup"
    private const val KEY_STARTED_AT = "accessibility_setup_started_at"
    private const val VALID_FOR_MS = 10 * 60 * 1000L

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // commit, not apply: the app may be force-stopped at any moment after this.
    @SuppressLint("ApplySharedPref")
    fun start(context: Context) {
        prefs(context).edit().putLong(KEY_STARTED_AT, System.currentTimeMillis()).commit()
    }

    /** True once, if setup was started in the last few minutes. */
    @SuppressLint("ApplySharedPref")
    fun consume(context: Context): Boolean {
        val startedAt = prefs(context).getLong(KEY_STARTED_AT, 0L)
        if (startedAt == 0L) return false
        prefs(context).edit().remove(KEY_STARTED_AT).commit()
        return System.currentTimeMillis() - startedAt in 0..VALID_FOR_MS
    }
}
