package com.victor.datamonitor

import android.app.Activity
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import java.util.Calendar

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var grantBtn: Button
    private lateinit var list: ListView
    private var days = 0 // 0 = today, 7 = week, 30 = month

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 64, 32, 32)
        }
        status = TextView(this).apply { textSize = 16f }
        grantBtn = Button(this).apply {
            text = "Grant Usage Access"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        }
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun tab(label: String, d: Int) = Button(this).apply {
            text = label
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { days = d; load() }
        }
        bar.addView(tab("Today", 0))
        bar.addView(tab("Week", 7))
        bar.addView(tab("Month", 30))
        list = ListView(this)

        root.addView(status)
        root.addView(grantBtn)
        root.addView(bar)
        root.addView(list)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    @Suppress("DEPRECATION")
    private fun hasAccess(): Boolean {
        val ops = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun load() {
        if (!hasAccess()) {
            status.text = "Allow \"Data Monitor\" in Usage Access, then come back."
            grantBtn.visibility = android.view.View.VISIBLE
            list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, emptyList<String>())
            return
        }
        grantBtn.visibility = android.view.View.GONE

        val now = System.currentTimeMillis()
        val start = if (days == 0) {
            Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        } else now - days * 24L * 60 * 60 * 1000

        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val stats = usm.queryAndAggregateUsageStats(start, now)
        val pm = packageManager

        val rows = stats.values
            .filter { it.totalTimeInForeground > 60_000 }
            .sortedByDescending { it.totalTimeInForeground }
            .map {
                val name = try {
                    pm.getApplicationLabel(pm.getApplicationInfo(it.packageName, 0)).toString()
                } catch (e: Exception) { it.packageName }
                Pair(name, it.totalTimeInForeground)
            }

        val total = rows.sumOf { it.second }
        val label = when (days) { 0 -> "today"; 7 -> "last 7 days"; else -> "last 30 days" }
        status.text = "Screen time $label: ${fmt(total)}"
        list.adapter = ArrayAdapter(
            this, android.R.layout.simple_list_item_1,
            rows.map { "${it.first}  -  ${fmt(it.second)}" }
        )
    }

    private fun fmt(ms: Long): String {
        val m = ms / 60_000
        return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
    }
}
