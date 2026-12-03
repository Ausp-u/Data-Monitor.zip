package com.victor.datamonitor

import android.content.Context

object BundleStore {
    private const val HOUR = 3_600_000L

    private fun p(c: Context) = c.getSharedPreferences("bundle", Context.MODE_PRIVATE)

    fun isSet(c: Context) = p(c).getFloat("sizeGb", 0f) > 0f
    fun sizeBytes(c: Context): Long = (p(c).getFloat("sizeGb", 0f) * 1_000_000_000.0).toLong()
    fun start(c: Context): Long = p(c).getLong("start", 0L)
    fun baseline(c: Context): Long = p(c).getLong("baseline", 0L)

    private fun hourStart(ms: Long): Long = ms - ms % HOUR

    /** Android stores network usage in hourly slices, so counting begins at the start of the purchase hour. */
    fun countStart(c: Context): Long = hourStart(start(c))

    /**
     * Data already used in the purchase hour, before the bundle was bought.
     * It is estimated and then taken off, so a bundle bought "now" starts near 0%.
     */
    private fun estimateBaseline(c: Context, startMs: Long): Long {
        val hs = hourStart(startMs)
        val he = hs + HOUR
        val now = System.currentTimeMillis()
        val elapsed = minOf(now, he) - hs
        if (elapsed <= 0L) return 0L
        val bucket = DataStats.total(c, hs, he)
        val frac = ((startMs - hs).toDouble() / elapsed).coerceIn(0.0, 1.0)
        return (bucket * frac).toLong()
    }

    /** Everything the phone used from the start of the purchase hour until now. */
    private fun rawSince(c: Context, now: Long): Long =
        DataStats.total(c, countStart(c), hourStart(now) + HOUR)

    /** Mobile data used since the bundle was bought. */
    fun usedSince(c: Context, now: Long): Long = maxOf(0L, rawSince(c, now) - baseline(c))

    /** Per-app usage since the bundle was bought (before-purchase share removed proportionally). */
    fun appsSince(c: Context, now: Long): List<AppUse> {
        val apps = DataStats.byApp(c, countStart(c), hourStart(now) + HOUR)
        val raw = rawSince(c, now)
        if (raw <= 0L) return apps
        val keep = usedSince(c, now).toDouble() / raw
        return apps
            .map { AppUse(it.name, it.pkg, (it.value * keep).toLong()) }
            .filter { it.value > 0L }
            .sortedByDescending { it.value }
    }

    fun name(c: Context): String = p(c).getString("name", "Victor") ?: "Victor"
    fun lastMilestone(c: Context): Int = p(c).getInt("last", 0)
    fun setLastMilestone(c: Context, v: Int) = p(c).edit().putInt("last", v).apply()

    fun save(c: Context, sizeGb: Float, startMs: Long, name: String) {
        val base = try { estimateBaseline(c, startMs) } catch (e: Exception) { 0L }
        p(c).edit()
            .putFloat("sizeGb", sizeGb)
            .putLong("start", startMs)
            .putLong("baseline", base)
            .putString("name", name)
            .putInt("last", 0)
            .apply()
    }
}
