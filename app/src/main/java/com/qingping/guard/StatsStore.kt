package com.qingping.guard

import android.content.Context

object StatsStore {
    private const val PREFS = "qingping_stats"
    private const val KEY_DETECTED = "detected"
    private const val KEY_SUCCESS = "success"
    private const val KEY_FAILED = "failed"
    private const val KEY_LAST_PACKAGE = "last_package"
    private const val KEY_LAST_TIME = "last_time"
    private const val KEY_ENABLED = "protection_enabled"
    private const val KEY_BOOT_TIME = "last_boot_time"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context) = prefs(context).getBoolean(KEY_ENABLED, true)
    fun setEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, value).apply()
    }

    fun detected(context: Context, packageName: String) {
        val p = prefs(context)
        p.edit()
            .putInt(KEY_DETECTED, p.getInt(KEY_DETECTED, 0) + 1)
            .putString(KEY_LAST_PACKAGE, packageName)
            .putLong(KEY_LAST_TIME, System.currentTimeMillis())
            .apply()
    }

    fun success(context: Context) {
        val p = prefs(context)
        p.edit().putInt(KEY_SUCCESS, p.getInt(KEY_SUCCESS, 0) + 1).apply()
    }

    fun failed(context: Context) {
        val p = prefs(context)
        p.edit().putInt(KEY_FAILED, p.getInt(KEY_FAILED, 0) + 1).apply()
    }

    fun boot(context: Context) {
        prefs(context).edit().putLong(KEY_BOOT_TIME, System.currentTimeMillis()).apply()
    }

    fun detectedCount(context: Context) = prefs(context).getInt(KEY_DETECTED, 0)
    fun successCount(context: Context) = prefs(context).getInt(KEY_SUCCESS, 0)
    fun failedCount(context: Context) = prefs(context).getInt(KEY_FAILED, 0)
    fun lastPackage(context: Context) = prefs(context).getString(KEY_LAST_PACKAGE, "暂无") ?: "暂无"

    fun clear(context: Context) {
        prefs(context).edit()
            .putInt(KEY_DETECTED, 0)
            .putInt(KEY_SUCCESS, 0)
            .putInt(KEY_FAILED, 0)
            .remove(KEY_LAST_PACKAGE)
            .remove(KEY_LAST_TIME)
            .apply()
    }
}
