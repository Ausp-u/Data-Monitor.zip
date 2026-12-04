package com.victor.datamonitor

import android.content.Context
import org.json.JSONObject

object BundleStore {
    private const val HOUR = 3_600_000L

    private fun p(c: Context) = c.getSharedPreferences("bundle", Context.MODE_PRIVATE)

    fun isSet(c: Context) = p(c).getFloat("sizeGb", 0f) > 0f
    fun sizeBytes(c: Context): Long = (p(c).getFloat("sizeGb", 0f) * 1_000_000_000.0).toLong()
    fun start(c: Context): Long = p(c).getLong("start", 0L)
    fun baseline(c: Context): Long = p(c).getLong("baseline", 0L)

    /** Time the bundle expires in milliseconds, or 0 if no expiry was set. */
    fun expiry(c: Context): Long = p(c).getLong("expiry", 0L)

    private fun hourStart(ms: Long): Long = ms - ms % HOUR

    /** Android stores network usage in hourly slices, so counting begins at the start of the purchase hour. */
    fun countStart(c: Context): Long = hourStart(start(c))

    /** Per-app data used in the purchase hour before the bundle was bought, or null for older saves. */
    private fun baselineApps(c: Context): Map<String, Long>? {
        val s = p(c).getString("baselineApps", null) ?: return null
        return try {
            val o = JSONObject(s)
            val m = HashMap<String, Long>()
            for (k in o.keys()) m[k] = o.getLong(k)
            m
        } catch (e: Exception) { null }
    }

    /**
     * Estimates what the phone, and each app, had already used in the purchase hour before the bundle
     * was bought. This is taken off so a bundle bought "now" starts near 0%.
     */
    private fun estimate(c: Context, startMs: Long): Pair<Long, Map<String, Long>> {
        val now = System.currentTimeMillis()
        val hs = hourStart(startMs)

        // Bought just now: everything recorded so far counts as "before", so the bundle starts at 0.
        if (now - startMs <= 15 * 60_000L) {
            val end = hourStart(now) + HOUR
            val apps = HashMap<String, Long>()
            for (a in DataStats.byApp(c, hs, end)) apps[a.name] = a.value
            return Pair(DataStats.total(c, hs, end), apps)
        }

        // Bought earlier: estimate the share of the purchase hour that came before the purchase.
        val he = hs + HOUR
        val elapsed = minOf(now, he) - hs
        if (elapsed <= 0L) return Pair(0L, emptyMap<String, Long>())
        val frac = ((startMs - hs).toDouble() / elapsed).coerceIn(0.0, 1.0)
        val total = (DataStats.total(c, hs, he) * frac).toLong()
        val apps = HashMap<String, Long>()
        for (a in DataStats.byApp(c, hs, he)) apps[a.name] = (a.value * frac).toLong()
        return Pair(total, apps)
    }

    /** Everything the phone used from the start of the purchase hour until now. */
    private fun rawSince(c: Context, now: Long): Long =
        DataStats.total(c, countStart(c), hourStart(now) + HOUR)

    /** Mobile data used since the bundle was bought. */
    fun usedSince(c: Context, now: Long): Long = maxOf(0L, rawSince(c, now) - baseline(c))

    /** Per-app usage since the bundle was bought. */
    fun appsSince(c: Context, now: Long): List<AppUse> {
        val apps = DataStats.byApp(c, countStart(c), hourStart(now) + HOUR)
        val base = baselineApps(c)
        val result = if (base != null) {
            apps.map { AppUse(it.name, it.pkg, maxOf(0L, it.value - (base[it.name] ?: 0L))) }
        } else {
            val raw = rawSince(c, now)
            if (raw <= 0L) apps else {
                val keep = usedSince(c, now).toDouble() / raw
                apps.map { AppUse(it.name, it.pkg, (it.value * keep).toLong()) }
            }
        }
        return result.filter { it.value > 0L }.sortedByDescending { it.value }
    }

    fun name(c: Context): String = (p(c).getString("name", "Victor") ?: "Victor").trim()
    fun lastMilestone(c: Context): Int = p(c).getInt("last", 0)
    fun setLastMilestone(c: Context, v: Int) = p(c).edit().putInt("last", v).apply()

    fun save(c: Context, sizeGb: Float, startMs: Long, name: String, expiryMs: Long = 0L) {
        val est = try { estimate(c, startMs) } catch (e: Exception) { Pair(0L, emptyMap<String, Long>()) }
        val json = JSONObject()
        for ((k, v) in est.second) json.put(k, v)
        p(c).edit()
            .putFloat("sizeGb", sizeGb)
            .putLong("start", startMs)
            .putLong("baseline", est.first)
            .putLong("expiry", expiryMs)
            .putString("baselineApps", json.toString())
            .putString("name", name)
            .putInt("last", 0)
            .apply()
    }
}
