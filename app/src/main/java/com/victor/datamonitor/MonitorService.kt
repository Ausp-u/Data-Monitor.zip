package com.victor.datamonitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder

/** Keeps running in the background and checks bundle and limit alerts every 30 seconds. */
class MonitorService : Service() {

    private var thread: HandlerThread? = null
    private var handler: Handler? = null

    private val tick = object : Runnable {
        override fun run() {
            try { BundleMonitor.check(applicationContext) } catch (e: Exception) { }
            try { LimitMonitor.check(applicationContext) } catch (e: Exception) { }
            handler?.postDelayed(this, 30_000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground()
        if (thread == null) {
            val t = HandlerThread("monitor")
            t.start()
            thread = t
            handler = Handler(t.looper)
            handler?.post(tick)
        }
        return START_STICKY
    }

    private fun goForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel("monitor", "Background monitoring", NotificationManager.IMPORTANCE_LOW)
        )
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, "monitor")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Data Monitor is watching your usage")
            .setContentText("Alerts are checked about every 30 seconds")
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    override fun onDestroy() {
        handler?.removeCallbacksAndMessages(null)
        thread?.quitSafely()
        thread = null
        handler = null
        super.onDestroy()
    }

    companion object {
        /** Starts live monitoring if the user has a bundle or limits and has not turned it off. */
        fun ensure(ctx: Context) {
            val live = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("live", true)
            if (!live) return
            if (!BundleStore.isSet(ctx) && LimitStore.all(ctx).isEmpty()) return
            try {
                ctx.startForegroundService(Intent(ctx, MonitorService::class.java))
            } catch (e: Exception) { }
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, MonitorService::class.java))
        }
    }
}
