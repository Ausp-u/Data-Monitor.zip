package com.victor.datamonitor

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context

class BundleJobService : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        try { BundleMonitor.check(applicationContext) } catch (e: Exception) { }
        try { LimitMonitor.check(applicationContext) } catch (e: Exception) { }
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = true

    companion object {
        fun schedule(ctx: Context) {
            val js = ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            if (js.getPendingJob(1) != null) return
            val info = JobInfo.Builder(1, ComponentName(ctx, BundleJobService::class.java))
                .setPeriodic(15 * 60 * 1000L)
                .setPersisted(true)
                .build()
            js.schedule(info)
        }
    }
}
