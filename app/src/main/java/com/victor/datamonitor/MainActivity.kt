package com.victor.datamonitor

import android.app.Activity
import android.app.AlertDialog
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class MainActivity : Activity() {

    private val BLUE = Color.parseColor("#1E88E5")
    private val GREEN = Color.parseColor("#2E9E5B")
    private val RED = Color.parseColor("#E5534B")
    private val BG = Color.parseColor("#F2F5F9")
    private val DARK = Color.parseColor("#1F2937")
    private val MUTED = Color.parseColor("#6B7280")
    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    private lateinit var subtitle: TextView
    private lateinit var periodBar: LinearLayout
    private lateinit var bundleBtn: TextView
    private lateinit var body: LinearLayout
    private val modeTabs = ArrayList<TextView>()
    private val periodTabs = ArrayList<TextView>()

    private var days = 0   // 0 = today, 7 = week, 30 = month
    private var mode = 0   // 0 = time, 1 = data, 2 = bundle

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, r: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(r).toFloat()
    }

    private fun label(s: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = s
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(Color.WHITE, 20)
        setPadding(dp(18), dp(16), dp(18), dp(16))
        elevation = dp(3).toFloat()
        layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, 0, 0, dp(14)) }
    }

    private fun pill(txt: String, onClick: () -> Unit) = TextView(this).apply {
        text = txt
        gravity = Gravity.CENTER
        textSize = 14f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(10), 0, dp(10))
        layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(4), 0, dp(4), 0) }
        setOnClickListener { onClick() }
    }

    private fun style(t: TextView, selected: Boolean, onHeader: Boolean) {
        if (onHeader) {
            t.background = rounded(if (selected) Color.WHITE else Color.parseColor("#33FFFFFF"), 22)
            t.setTextColor(if (selected) BLUE else Color.WHITE)
        } else {
            t.background = rounded(if (selected) BLUE else Color.WHITE, 22)
            t.setTextColor(if (selected) Color.WHITE else MUTED)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#1565C0")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
        }

        // Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(18))
            val r = dp(28).toFloat()
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#1565C0"), Color.parseColor("#2E9E5B"))
            ).apply { cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, r, r, r, r) }
            elevation = dp(6).toFloat()
        }
        header.addView(label("Data Monitor", 24f, Color.WHITE, true).apply { setPadding(dp(4), 0, 0, 0) })
        subtitle = label("", 14f, Color.parseColor("#E6F0FF")).apply { setPadding(dp(4), 0, 0, dp(14)) }
        header.addView(subtitle)

        val modeBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Time", "Data", "Bundle").forEachIndexed { i, n ->
            val t = pill(n) { mode = i; load() }
            modeTabs.add(t); modeBar.addView(t)
        }
        header.addView(modeBar)
        root.addView(header)

        // Scrollable content
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        periodBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, 0, 0, dp(14)) }
        }
        listOf("Today" to 0, "Week" to 7, "Month" to 30).forEach { (n, d) ->
            val t = pill(n) { days = d; load() }
            periodTabs.add(t); periodBar.addView(t)
        }
        bundleBtn = pill("Set / change bundle") { bundleDialog() }.apply {
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, 0, 0, dp(14)) }
            background = rounded(GREEN, 22)
            setTextColor(Color.WHITE)
        }
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        content.addView(periodBar)
        content.addView(bundleBtn)
        content.addView(body)
        content.addView(label("\u00A9 Auspicious 2026. All rights reserved.", 12f, MUTED).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(8))
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
        })
        root.addView(ScrollView(this).apply { addView(content) })
        setContentView(root)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        if (BundleStore.isSet(this)) BundleJobService.schedule(this)
        load()
    }

    @Suppress("DEPRECATION")
    private fun hasAccess(): Boolean {
        val ops = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val m = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        return m == AppOpsManager.MODE_ALLOWED
    }

    private fun startOfPeriod(now: Long): Long =
        if (days == 0) {
            Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        } else now - days * 24L * 60 * 60 * 1000

    private fun summary(title: String, big: String, color: Int, caption: String): LinearLayout {
        val c = card()
        c.addView(label(title, 13f, MUTED))
        c.addView(label(big, 36f, color, true).apply { setPadding(0, dp(4), 0, 0) })
        c.addView(label(caption, 13f, MUTED))
        return c
    }

    private fun appRows(title: String, items: List<Pair<String, Long>>, fmt: (Long) -> String): LinearLayout {
        val c = card()
        c.addView(label(title, 16f, DARK, true))
        if (items.isEmpty()) {
            c.addView(label("Nothing recorded for this period yet.", 14f, MUTED).apply { setPadding(0, dp(10), 0, 0) })
            return c
        }
        val total = items.sumOf { it.second }.coerceAtLeast(1L)
        val max = items.maxOf { it.second }.coerceAtLeast(1L)
        for ((name, v) in items.take(30)) {
            val share = v * 100.0 / total
            val color = when {
                share >= 40 -> RED
                share >= 15 -> BLUE
                else -> GREEN
            }
            val top = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(14), 0, dp(6))
            }
            top.addView(label(name, 14f, DARK).apply {
                layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            top.addView(label(fmt(v), 14f, color, true))
            val track = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                weightSum = 1000f
                background = rounded(Color.parseColor("#E8EDF3"), 6)
                layoutParams = LinearLayout.LayoutParams(MATCH, dp(8))
            }
            val w = maxOf(1, (v * 1000 / max).toInt())
            track.addView(View(this).apply {
                background = rounded(color, 6)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, w.toFloat())
            })
            c.addView(top)
            c.addView(track)
        }
        return c
    }

    private fun stat(title: String, value: String, color: Int): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
            addView(label(value, 16f, color, true).apply { gravity = Gravity.CENTER })
            addView(label(title, 12f, MUTED).apply { gravity = Gravity.CENTER })
        }

    private fun load() {
        subtitle.text = "Hello, ${BundleStore.name(this)}"
        modeTabs.forEachIndexed { i, t -> style(t, i == mode, true) }
        periodTabs.forEachIndexed { i, t -> style(t, listOf(0, 7, 30)[i] == days, false) }
        periodBar.visibility = if (mode == 2) View.GONE else View.VISIBLE
        bundleBtn.visibility = if (mode == 2) View.VISIBLE else View.GONE
        body.removeAllViews()

        if (!hasAccess()) {
            periodBar.visibility = View.GONE
            bundleBtn.visibility = View.GONE
            val c = card()
            c.addView(label("Permission needed", 16f, RED, true))
            c.addView(label(
                "Allow \"Data Monitor\" in Usage Access so it can measure app time and data. Then come back here.",
                14f, MUTED
            ).apply { setPadding(0, dp(8), 0, dp(12)) })
            c.addView(pill("Grant Usage Access") {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
                background = rounded(RED, 22)
                setTextColor(Color.WHITE)
            })
            body.addView(c)
            return
        }

        val now = System.currentTimeMillis()
        val periodLabel = when (days) { 0 -> "today"; 7 -> "last 7 days"; else -> "last 30 days" }

        when (mode) {
            0 -> {
                val start = startOfPeriod(now)
                val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                val pm = packageManager
                val rows = usm.queryAndAggregateUsageStats(start, now).values
                    .filter { it.totalTimeInForeground > 60_000 }
                    .sortedByDescending { it.totalTimeInForeground }
                    .map {
                        val name = try {
                            pm.getApplicationLabel(pm.getApplicationInfo(it.packageName, 0)).toString()
                        } catch (e: Exception) { it.packageName }
                        Pair(name, it.totalTimeInForeground)
                    }
                body.addView(summary("Screen time ($periodLabel)", fmtTime(rows.sumOf { it.second }), BLUE, "Across all apps"))
                body.addView(appRows("Time by app", rows) { fmtTime(it) })
            }
            1 -> {
                val start = startOfPeriod(now)
                val total = DataStats.total(this, start, now)
                body.addView(summary("Mobile data ($periodLabel)", DataStats.fmt(total), GREEN, "Whole phone, mobile data only"))
                body.addView(appRows("Data by app", DataStats.byApp(this, start, now)) { DataStats.fmt(it) })
            }
            else -> {
                if (!BundleStore.isSet(this)) {
                    val c = card()
                    c.addView(label("No bundle set yet", 16f, DARK, true))
                    c.addView(label(
                        "Tap \"Set / change bundle\" and enter your bundle size to get alerts at every 10%.",
                        14f, MUTED
                    ).apply { setPadding(0, dp(8), 0, 0) })
                    body.addView(c)
                } else {
                    BundleMonitor.check(this)
                    val start = BundleStore.start(this)
                    val size = BundleStore.sizeBytes(this)
                    val used = DataStats.total(this, start, now)
                    val pct = (used * 100.0 / size).toInt()
                    val color = when {
                        pct >= 80 -> RED
                        pct >= 50 -> BLUE
                        else -> GREEN
                    }
                    if (pct >= 80) {
                        val warn = card().apply { background = rounded(Color.parseColor("#FDECEA"), 16) }
                        warn.addView(label(
                            if (pct >= 100) "Your bundle is finished." else "Your bundle is running low.",
                            14f, RED, true
                        ))
                        body.addView(warn)
                    }
                    val g = card()
                    g.addView(GaugeView(this).apply {
                        percent = pct
                        arcColor = color
                        big = "$pct%"
                        small = "of bundle used"
                        layoutParams = LinearLayout.LayoutParams(MATCH, dp(220))
                    })
                    val stats = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setPadding(0, dp(8), 0, 0)
                    }
                    stats.addView(stat("Used", DataStats.fmt(used), BLUE))
                    stats.addView(stat("Remaining", DataStats.fmt(maxOf(0L, size - used)), GREEN))
                    stats.addView(stat("Bundle", DataStats.fmt(size), DARK))
                    g.addView(stats)
                    g.addView(label(
                        "Estimate from phone measurements. Your network may show slightly different figures.",
                        12f, MUTED
                    ).apply { setPadding(0, dp(12), 0, 0) })
                    body.addView(g)
                    body.addView(appRows("Bundle usage by app", DataStats.byApp(this, start, now)) { DataStats.fmt(it) })
                }
            }
        }
    }

    private fun bundleDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
        }
        val dec = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        fun field(hint: String, type: Int, def: String) = EditText(this).apply {
            this.hint = hint; inputType = type; setText(def)
        }
        val name = field("Your name", InputType.TYPE_CLASS_TEXT, BundleStore.name(this))
        val size = field("Bundle size in GB (e.g. 3)", dec, "")
        val ago = field("Bought how many hours ago (0 = now)", dec, "0")
        box.addView(name); box.addView(size); box.addView(ago)

        AlertDialog.Builder(this)
            .setTitle("Set bundle")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                val gb = size.text.toString().toFloatOrNull()
                val hours = ago.text.toString().toFloatOrNull() ?: 0f
                if (gb == null || gb <= 0f) {
                    Toast.makeText(this, "Enter a bundle size", Toast.LENGTH_SHORT).show()
                } else {
                    val startMs = System.currentTimeMillis() - (hours * 3_600_000).toLong()
                    BundleStore.save(this, gb, startMs, name.text.toString().ifBlank { "Victor" })
                    BundleJobService.schedule(this)
                    load()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun fmtTime(ms: Long): String {
        val m = ms / 60_000
        return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
    }
}
