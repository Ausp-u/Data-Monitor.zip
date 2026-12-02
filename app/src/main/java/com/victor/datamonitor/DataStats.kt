package com.victor.datamonitor

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager

object DataStats {

    private fun nsm(ctx: Context) =
        ctx.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager

    /** Total mobile data (down + up) used by the whole phone. */
    fun total(ctx: Context, start: Long, end: Long): Long = try {
        val b = nsm(ctx).querySummaryForDevice(ConnectivityManager.TYPE_MOBILE, null, start, end)
        b.rxBytes + b.txBytes
    } catch (e: Exception) { 0L }

    /** Mobile data per uid. */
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

    /** Mobile data per app name, biggest first. */
    fun byApp(ctx: Context, start: Long, end: Long): List<Pair<String, Long>> {
        val merged = HashMap<String, Long>()
        for ((uid, bytes) in byUid(ctx, start, end)) {
            if (bytes <= 0) continue
            val name = label(ctx, uid)
            merged[name] = (merged[name] ?: 0L) + bytes
        }
        return merged.toList().sortedByDescending { it.second }
    }

    private fun label(ctx: Context, uid: Int): String {
        val pm = ctx.packageManager
        return when (uid) {
            NetworkStats.Bucket.UID_REMOVED -> "Removed apps"
            NetworkStats.Bucket.UID_TETHERING -> "Hotspot / tethering"
            else -> {
                val pk = pm.getPackagesForUid(uid)
                if (pk.isNullOrEmpty()) "System ($uid)" else try {
                    pm.getApplicationLabel(pm.getApplicationInfo(pk[0], 0)).toString()
                } catch (e: Exception) { pk[0] }
            }
        }
    }

    fun fmt(b: Long): String = when {
        b >= 1_000_000_000L -> String.format("%.2f GB", b / 1e9)
        b >= 1_000_000L -> String.format("%.0f MB", b / 1e6)
        else -> "${b / 1000} KB"
    }
}
