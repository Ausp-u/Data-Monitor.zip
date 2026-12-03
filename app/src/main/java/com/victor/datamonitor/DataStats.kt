package com.victor.datamonitor

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager

/** One row in a usage list: app name, package (for its icon) and amount (bytes or milliseconds). */
data class AppUse(val name: String, val pkg: String?, val value: Long)

object DataStats {

    private fun nsm(ctx: Context) =
        ctx.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager

    /** Total mobile data (down + up) used by the whole phone. */
    fun total(ctx: Context, start: Long, end: Long): Long = try {
        val b = nsm(ctx).querySummaryForDevice(ConnectivityManager.TYPE_MOBILE, null, start, end)
        b.rxBytes + b.txBytes
    } catch (e: Exception) { 0L }

    private fun byUid(ctx: Context, start: Long, end: Long): Map<Int, Long> {
        val out = HashMap<Int, Long>()
        try {
            val stats = nsm(ctx).querySummary(ConnectivityManager.TYPE_MOBILE, null, start, end)
            val b = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(b)
                out[b.uid] = (out[b.uid] ?: 0L) + b.rxBytes + b.txBytes
            }
            stats.close()
        } catch (e: Exception) { }
        return out
    }

    /** Mobile data per app, biggest first. */
    fun byApp(ctx: Context, start: Long, end: Long): List<AppUse> {
        val merged = HashMap<String, AppUse>()
        for ((uid, bytes) in byUid(ctx, start, end)) {
            if (bytes <= 0) continue
            val id = identify(ctx, uid)
            val prev = merged[id.first]
            merged[id.first] = AppUse(id.first, prev?.pkg ?: id.second, (prev?.value ?: 0L) + bytes)
        }
        return merged.values.sortedByDescending { it.value }
    }

    private fun identify(ctx: Context, uid: Int): Pair<String, String?> {
        if (uid == NetworkStats.Bucket.UID_REMOVED) return Pair("Removed apps", null)
        if (uid == NetworkStats.Bucket.UID_TETHERING) return Pair("Hotspot / tethering", null)
        val pm = ctx.packageManager
        val pk = pm.getPackagesForUid(uid)
        if (pk.isNullOrEmpty()) return Pair("System ($uid)", null)
        return try {
            Pair(pm.getApplicationLabel(pm.getApplicationInfo(pk[0], 0)).toString(), pk[0])
        } catch (e: Exception) {
            Pair(pk[0], pk[0])
        }
    }

    fun fmt(b: Long): String = when {
        b >= 1_000_000_000L -> String.format("%.2f GB", b / 1e9)
        b >= 1_000_000L -> String.format("%.0f MB", b / 1e6)
        else -> "${b / 1000} KB"
    }
}
