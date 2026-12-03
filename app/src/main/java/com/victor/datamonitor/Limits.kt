package com.victor.datamonitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** kind: 0 = data, 1 = time. period: 0 = daily, 1 = weekly, 2 = monthly. pkg null = all apps. */
data class Limit(
    val id: String,
    val kind: Int,
    val period: Int,
    val pkg: String?,
    val name: String,
    val amount: Long
)

object LimitStore {
    private fun p(c: Context) = c.getSharedPreferences("limits", Context.MODE_PRIVATE)
    private fun s(c: Context) = c.getSharedPreferences("limit_state", Context.MODE_PRIVATE)

    fun all(c: Context): List<Limit> {
        val out = ArrayList<Limit>()
        try {
            val arr = JSONArray(p(c).getString("list", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val pk = o.optString("pkg", "")
                out.add(
                    Limit(
                        o.getString("id"), o.getInt("kind"), o.getInt("period"),
                        if (pk.isEmpty()) null else pk, o.getString("name"), o.getLong("amount")
                    )
                )
            }
        } catch (e: Exception) { }
        return out
    }

    private fun save(c: Context, list: List<Limit>) {
        val arr = JSONArray()
        for (l in list) {
            val o = JSONObject()
            o.put("id", l.id)
            o.put("kind", l.kind)
            o.put("period", l.period)
            o.put("pkg", l.pkg ?: "")
            o.put("name", l.name)
            o.put("amount", l.amount)
            arr.put(o)
        }
        p(c).edit().putString("list", arr.toString()).apply()
    }

    fun add(c: Context, l: Limit) = save(c, all(c) + l)
    fun remove(c: Context, id: String) = save(c, all(c).filter { it.id != id })

    fun mark(c: Context, key: String): Long = s(c).getLong(key, 0L)
    fun setMark(c: Context, key: String, v: Long) = s(c).edit().putLong(key, v).apply()
}

object LimitMonitor {
    private const val CHANNEL = "limits"
    val periodNames = listOf("Daily", "Weekly", "Monthly")
    private val periodWords = listOf("today", "this week", "this month")

    /** Start of the current day, week (Monday) or month. */
    fun windowStart(period: Int, now: Long): Long {
        val c = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        when (period) {
            1 -> {
                val back = (c.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
                c.add(Calendar.DAY_OF_YEAR, -back)
            }
            2 -> c.set(Calendar.DAY_OF_MONTH, 1)
        }
        return c.timeInMillis
    }

    fun used(ctx: Context, l: Limit, start: Long, now: Long): Long = try {
        if (l.kind == 0) {
            if (l.pkg == null) DataStats.total(ctx, start, now)
            else DataStats.byApp(ctx, start, now).firstOrNull { it.pkg == l.pkg }?.value ?: 0L
        } else {
            val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val map = usm.queryAndAggregateUsageStats(start, now)
            if (l.pkg == null) map.values.sumOf { it.totalTimeInForeground }
            else map[l.pkg]?.totalTimeInForeground ?: 0L
        }
    } catch (e: Exception) { 0L }

    fun fmtTime(ms: Long): String {
        val m = ms / 60_000
        return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
    }

    fun fmtAmount(kind: Int, v: Long): String = if (kind == 0) DataStats.fmt(v) else fmtTime(v)

    fun check(ctx: Context) {
        val limits = LimitStore.all(ctx)
        if (limits.isEmpty()) return
        val now = System.currentTimeMillis()
        for (l in limits) {
            if (l.amount <= 0) continue
            val start = windowStart(l.period, now)
            val usedNow = used(ctx, l, start, now)
            val ratio = usedNow.toDouble() / l.amount
            val keyW = l.id + "_w"
            val keyE = l.id + "_e"
            if (ratio >= 1.0) {
                if (LimitStore.mark(ctx, keyE) != start) {
                    send(ctx, l, usedNow, true)
                    LimitStore.setMark(ctx, keyE, start)
                    LimitStore.setMark(ctx, keyW, start)
                }
            } else if (ratio >= 0.8) {
                if (LimitStore.mark(ctx, keyW) != start) {
                    send(ctx, l, usedNow, false)
                    LimitStore.setMark(ctx, keyW, start)
                }
            }
        }
    }

    private fun send(ctx: Context, l: Limit, used: Long, reached: Boolean) {
        val user = BundleStore.name(ctx)
        val word = periodWords[l.period]
        val usedTxt = fmtAmount(l.kind, used)
        val limitTxt = fmtAmount(l.kind, l.amount)
        val body = if (l.kind == 0) {
            "Dear $user, ${l.name} has used $usedTxt of mobile data $word. Your ${periodNames[l.period].lowercase()} limit is $limitTxt."
        } else {
            "Dear $user, you have spent $usedTxt on ${l.name} $word. Your ${periodNames[l.period].lowercase()} limit is $limitTxt."
        }
        val title = if (reached) "${l.name}: limit reached" else "${l.name}: 80% of your limit used"

        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Usage limits", NotificationManager.IMPORTANCE_HIGH)
        )
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .build()
        nm.notify(2000 + (l.id.hashCode() and 0xFFFFF), n)
    }
}
