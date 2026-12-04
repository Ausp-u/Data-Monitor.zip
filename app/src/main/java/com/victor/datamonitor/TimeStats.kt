package com.victor.datamonitor

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context

/**
 * Screen time per app, built from Android's usage events so it only counts the time an app
 * was really on screen between start and end (never more than the time that has passed).
 */
object TimeStats {

    fun byApp(ctx: Context, start: Long, end: Long): List<AppUse> {
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val pm = ctx.packageManager
        val totals = HashMap<String, Long>()
        val seen = HashSet<String>()
        var cur: String? = null
        var since = 0L

        fun add(pkg: String, ms: Long) {
            if (ms > 0L) totals[pkg] = (totals[pkg] ?: 0L) + ms
        }
        fun close(at: Long) {
            val p = cur
            if (p != null) add(p, at - since)
            cur = null
        }

        try {
            val events = usm.queryEvents(start, end)
            val e = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                val t = e.timeStamp
                val pkg = e.packageName ?: continue
                when (e.eventType) {
                    1 -> { // activity resumed
                        seen.add(pkg)
                        if (cur != pkg) {
                            close(t)
                            cur = pkg
                            since = t
                        }
                    }
                    2 -> { // activity paused
                        if (cur == pkg) {
                            close(t)
                        } else if (cur == null && !seen.contains(pkg)) {
                            // it was already open when the period began
                            add(pkg, t - start)
                            seen.add(pkg)
                        }
                    }
                    23 -> { // activity stopped
                        if (cur == pkg) close(t)
                    }
                    16, 26 -> close(t) // screen off or shutdown
                }
            }
            close(end)
        } catch (ex: Exception) { }

        return totals.entries
            .filter { it.value > 60_000L }
            .sortedByDescending { it.value }
            .map {
                val name = try {
                    pm.getApplicationLabel(pm.getApplicationInfo(it.key, 0)).toString()
                } catch (e: Exception) { it.key }
                AppUse(name, it.key, it.value)
            }
    }
}
