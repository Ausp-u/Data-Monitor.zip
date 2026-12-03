package com.victor.datamonitor

import android.content.Context
import java.util.Calendar

object BundleStore {
    private fun p(c: Context) = c.getSharedPreferences("bundle", Context.MODE_PRIVATE)

    fun isSet(c: Context) = p(c).getFloat("sizeGb", 0f) > 0f
    fun sizeBytes(c: Context): Long = (p(c).getFloat("sizeGb", 0f) * 1_000_000_000.0).toLong()
    fun start(c: Context): Long = p(c).getLong("start", 0L)
    /** Android stores network usage in hourly slices, so count from the start of the purchase hour. */
    fun countStart(c: Context): Long = Calendar.getInstance().apply {
        timeInMillis = start(c)
        set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun name(c: Context): String = p(c).getString("name", "Victor") ?: "Victor"
    fun lastMilestone(c: Context): Int = p(c).getInt("last", 0)
    fun setLastMilestone(c: Context, v: Int) = p(c).edit().putInt("last", v).apply()

    fun save(c: Context, sizeGb: Float, startMs: Long, name: String) {
        p(c).edit()
            .putFloat("sizeGb", sizeGb)
            .putLong("start", startMs)
            .putString("name", name)
            .putInt("last", 0)
            .apply()
    }
}
