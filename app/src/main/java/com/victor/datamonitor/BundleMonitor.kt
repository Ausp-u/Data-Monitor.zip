package com.victor.datamonitor

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Notification
import android.content.Context

object BundleMonitor {
    private const val CHANNEL = "bundle"

    fun check(ctx: Context) {
        if (!BundleStore.isSet(ctx)) return
        val now = System.currentTimeMillis()
        val start = BundleStore.start(ctx)
        val size = BundleStore.sizeBytes(ctx)
        val used = DataStats.total(ctx, start, now)
        val pct = (used * 100.0 / size).toInt()
        val milestone = minOf(100, pct / 10 * 10)
        if (milestone < 10 || milestone <= BundleStore.lastMilestone(ctx)) return

        val apps = DataStats.byApp(ctx, start, now).take(4)
        val remaining = maxOf(0L, size - used)
        val sb = StringBuilder()
        sb.append("Used ${DataStats.fmt(used)} of ${DataStats.fmt(size)}. Remaining ${DataStats.fmt(remaining)}.")
        for ((name, bytes) in apps) sb.append("\n$name - ${DataStats.fmt(bytes)}")

        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Bundle usage", NotificationManager.IMPORTANCE_HIGH)
        )
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Dear ${BundleStore.name(ctx)}, you have used $milestone percent of your bundle")
            .setContentText("Used ${DataStats.fmt(used)} of ${DataStats.fmt(size)}")
            .setStyle(Notification.BigTextStyle().bigText(sb.toString()))
            .setAutoCancel(true)
            .build()
        nm.notify(milestone, n)
        BundleStore.setLastMilestone(ctx, milestone)
    }
}
