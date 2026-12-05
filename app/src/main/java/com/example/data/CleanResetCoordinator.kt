package com.example.data

import android.content.Context

/**
 * Coordinates a one-time, idempotent full business-data clean wipe on app upgrade so
 * stale legacy Room rows and SharedPreferences caches are purged once while preserving
 * all new user data entered afterward.
 */
object CleanResetCoordinator {
    internal const val PREFS_NAME = "buildx_app_maintenance"
    internal const val KEY_CLEAN_WIPE_V2026_12_05 = "clean_wipe_completed_v2026_12_05"

    fun shouldRunOneTimeCleanWipe(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getBoolean(KEY_CLEAN_WIPE_V2026_12_05, false)
    }

    fun markOneTimeCleanWipeDone(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_CLEAN_WIPE_V2026_12_05, true).commit()
    }
}
