package com.victor.datamonitor

import android.app.Activity
import android.app.AlertDialog
import android.app.AppOpsManager
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity() {

    private class TabItem(val box: LinearLayout, val icon: IconView, val txt: TextView)

    private val BLUE = Color.parseColor("#1E88E5")
    private val GREEN = Color.parseColor("#2E9E5B")
    private val RED = Color.parseColor("#E5534B")
    private val ORANGE = Color.parseColor("#FB8C00")
    private val YELLOW = Color.parseColor("#F4C20D")
    private val LIME = Color.parseColor("#8BC34A")
    private val WHITE = Color.WHITE

    private var BG = 0
    private var CARD = 0
    private var TEXT = 0
    private var MUTED = 0
    private var TRACK = 0
    private var dark = false
    private var scale = 1.0f

    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    private lateinit var subtitle: TextView
    private lateinit var periodBar: LinearLayout
    private lateinit var bundleBtn: TextView
    private lateinit var body: LinearLayout
    private val modeTabs = ArrayList<TabItem>()
    private val periodPills = ArrayList<Pair<TextView, Int>>()

    private var days = 0   // 0 = today, 7 = week, 30 = month
    private var mode = 0   // 0 = bundle, 1 = data, 2 = time, 3 = settings

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, r: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(r).toFloat()
    }

    private fun label(s: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = s
            textSize = size * scale
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(CARD, 20)
        setPadding(dp(18), dp(16), dp(18), dp(16))
        elevation = dp(3).toFloat()
        layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, 0, 0, dp(14)) }
    }

    private fun pill(txt: String, onClick: () -> Unit) = TextView(this).apply {
        text = txt
        gravity = Gravity.CENTER
        textSize = 14f * scale
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(10), 0, dp(10))
        layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(4), 0, dp(4), 0) }
        setOnClickListener { onClick() }
    }

    private fun tab(name: String, iconType: Int, onClick: () -> Unit): TabItem {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(10), dp(4), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(4), 0, dp(4), 0) }
            setOnClickListener { onClick() }
        }
        val icon = IconView(this, iconType).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { setMargins(0, 0, dp(6), 0) }
        }
        val txt = label(name, 14f, WHITE, true)
        box.addView(icon)
        box.addView(txt)
        return TabItem(box, icon, txt)
    }

    private fun styleTab(t: TabItem, selected: Boolean) {
        t.box.background = rounded(if (selected) WHITE else Color.parseColor("#33FFFFFF"), 22)
        val c = if (selected) BLUE else WHITE
        t.icon.color = c
        t.txt.setTextColor(c)
    }

    private fun loadSettings() {
        val sp = getSharedPreferences("settings", Context.MODE_PRIVATE)
        dark = when (sp.getInt("theme", 0)) {
            0 -> false
            1 -> true
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        scale = when (sp.getInt("font", 1)) { 0 -> 0.9f; 2 -> 1.2f; else -> 1.0f }
        if (dark) {
            BG = Color.parseColor("#0E1621"); CARD = Color.parseColor("#1B2635")
            TEXT = Color.parseColor("#E8EEF6"); MUTED = Color.parseColor("#9AA7B8")
            TRACK = Color.parseColor("#2A3647")
        } else {
            BG = Color.parseColor("#F2F5F9"); CARD = WHITE
            TEXT = Color.parseColor("#1F2937"); MUTED = Color.parseColor("#6B7280")
            TRACK = Color.parseColor("#E8EDF3")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadSettings()
        buildUi()
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }
    }

    private fun buildUi() {
        window.statusBarColor = Color.parseColor("#1E5BD8")
        modeTabs.clear()
        periodPills.clear()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(18))
            val r = dp(28).toFloat()
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#1E5BD8"), Color.parseColor("#14A85B"))
            ).apply { cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, r, r, r, r) }
            elevation = dp(6).toFloat()
        }
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        }
        titles.addView(label("Data Monitor", 24f, WHITE, true).apply { setPadding(dp(4), 0, 0, 0) })
        subtitle = label("", 14f, Color.parseColor("#E6F0FF")).apply { setPadding(dp(4), 0, 0, dp(14)) }
        titles.addView(subtitle)
        val gear = IconView(this, 3).apply {
            color = WHITE
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { setMargins(0, 0, dp(4), dp(10)) }
            setOnClickListener { mode = 3; load() }
        }
        topRow.addView(titles)
        topRow.addView(gear)
        header.addView(topRow)

        val modeBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Bundle", "Data", "Time").forEachIndexed { i, n ->
            val t = tab(n, i) { mode = i; load() }
            modeTabs.add(t)
            modeBar.addView(t.box)
        }
        header.addView(modeBar)
        root.addView(header)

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
            periodPills.add(Pair(t, d))
            periodBar.addView(t)
        }
        bundleBtn = pill("Set / change bundle") { bundleDialog() }.apply {
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, 0, 0, dp(14)) }
            background = rounded(GREEN, 22)
            setTextColor(WHITE)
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
        c.addView(label(title, 16f, TEXT, true))
        c.addView(label("Red = uses the most, green = uses the least", 12f, MUTED))
        if (items.isEmpty()) {
            c.addView(label("Nothing recorded for this period yet.", 14f, MUTED).apply { setPadding(0, dp(10), 0, 0) })
            return c
        }
        val max = items.maxOf { it.second }.coerceAtLeast(1L)
        for ((name, v) in items.take(30)) {
            val ratio = v.toDouble() / max
            val color = when {
                ratio >= 0.80 -> RED
                ratio >= 0.55 -> ORANGE
                ratio >= 0.35 -> YELLOW
                ratio >= 0.15 -> LIME
                else -> GREEN
            }
            val top = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(14), 0, dp(6))
            }
            top.addView(label(name, 14f, TEXT).apply {
                layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            top.addView(label(fmt(v), 14f, color, true))
            val track = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                weightSum = 1000f
                background = rounded(TRACK, 6)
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

    private fun segmented(options: List<String>, selected: Int, onPick: (Int) -> Unit): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, dp(10), 0, dp(18)) }
        }
        options.forEachIndexed { i, n ->
            row.addView(pill(n) { onPick(i) }.apply {
                background = rounded(if (i == selected) BLUE else TRACK, 22)
                setTextColor(if (i == selected) WHITE else MUTED)
            })
        }
        return row
    }

    private fun settingsCard(): LinearLayout {
        val sp = getSharedPreferences("settings", Context.MODE_PRIVATE)
        val c = card()
        c.addView(label("Settings", 18f, TEXT, true))
        c.addView(label("Theme", 13f, MUTED).apply { setPadding(0, dp(14), 0, 0) })
        c.addView(segmented(listOf("Light", "Dark", "System"), sp.getInt("theme", 0)) {
            sp.edit().putInt("theme", it).apply()
            loadSettings(); buildUi(); load()
        })
        c.addView(label("Font size", 13f, MUTED))
        c.addView(segmented(listOf("Small", "Medium", "Large"), sp.getInt("font", 1)) {
            sp.edit().putInt("font", it).apply()
            loadSettings(); buildUi(); load()
        })
        c.addView(label("Tap Bundle, Data or Time above to go back.", 12f, MUTED))
        return c
    }

    private fun load() {
        subtitle.text = "Hello, ${BundleStore.name(this)}"
        modeTabs.forEachIndexed { i, t -> styleTab(t, i == mode) }
        periodPills.forEach { (t, d) ->
            t.background = rounded(if (d == days) BLUE else CARD, 22)
            t.setTextColor(if (d == days) WHITE else MUTED)
        }
        periodBar.visibility = if (mode == 1 || mode == 2) View.VISIBLE else View.GONE
        bundleBtn.visibility = if (mode == 0) View.VISIBLE else View.GONE
        body.removeAllViews()

        if (mode == 3) {
            body.addView(settingsCard())
            return
        }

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
                setTextColor(WHITE)
            })
            body.addView(c)
            return
        }

        val now = System.currentTimeMillis()
        val periodLabel = when (days) { 0 -> "today"; 7 -> "last 7 days"; else -> "last 30 days" }

        when (mode) {
            0 -> {
                if (!BundleStore.isSet(this)) {
                    val c = card()
                    c.addView(label("No bundle set yet", 16f, TEXT, true))
                    c.addView(label(
                        "Tap \"Set / change bundle\" and enter your bundle size and when you bought it to get alerts at every 10%.",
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
                        pct >= 90 -> RED
                        pct >= 75 -> ORANGE
                        pct >= 50 -> BLUE
                        else -> GREEN
                    }
                    if (pct >= 80) {
                        val warn = card().apply {
                            background = rounded(if (dark) Color.parseColor("#3A1F20") else Color.parseColor("#FDECEA"), 16)
                        }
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
                        trackColor = TRACK
                        subColor = MUTED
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
                    stats.addView(stat("Bundle", DataStats.fmt(size), TEXT))
                    g.addView(stats)
                    val df = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault())
                    g.addView(label("Bought: ${df.format(start)}", 12f, MUTED).apply { setPadding(0, dp(12), 0, 0) })
                    g.addView(label(
                        "Estimate from phone measurements. Your network may show slightly different figures.",
                        12f, MUTED
                    ))
                    body.addView(g)
                    body.addView(appRows("Bundle usage by app", DataStats.byApp(this, start, now)) { DataStats.fmt(it) })
                }
            }
            1 -> {
                val start = startOfPeriod(now)
                val total = DataStats.total(this, start, now)
                body.addView(summary("Mobile data ($periodLabel)", DataStats.fmt(total), GREEN, "Whole phone, mobile data only"))
                body.addView(appRows("Data by app", DataStats.byApp(this, start, now)) { DataStats.fmt(it) })
            }
            else -> {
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
        }
    }

    private fun bundleDialog() {
        val themeId = if (dark) android.R.style.Theme_DeviceDefault_Dialog_Alert
        else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
        val txtColor = if (dark) Color.parseColor("#E8EEF6") else Color.parseColor("#1F2937")
        val btnBg = if (dark) Color.parseColor("#3A4658") else Color.parseColor("#E8EDF3")

        val cal = Calendar.getInstance()
        if (BundleStore.isSet(this)) cal.timeInMillis = BundleStore.start(this)
        val df = SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault())
        val tf = SimpleDateFormat("HH:mm", Locale.getDefault())

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val dec = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        val name = EditText(this).apply {
            hint = "Your name"
            inputType = InputType.TYPE_CLASS_TEXT
            setText(BundleStore.name(this@MainActivity))
        }
        val size = EditText(this).apply {
            hint = "Bundle size in GB (e.g. 3)"
            inputType = dec
            if (BundleStore.isSet(this@MainActivity)) {
                setText(String.format(Locale.US, "%.2f", BundleStore.sizeBytes(this@MainActivity) / 1e9))
            }
        }

        fun small(s: String) = TextView(this).apply {
            text = s
            textSize = 13f
            setTextColor(txtColor)
            setPadding(0, dp(14), 0, dp(4))
        }
        fun button(s: String) = TextView(this).apply {
            text = s
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(txtColor)
            setTypeface(typeface, Typeface.BOLD)
            background = rounded(btnBg, 12)
            setPadding(0, dp(12), 0, dp(12))
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
        }

        val dateBtn = button(df.format(cal.time))
        val timeBtn = button(tf.format(cal.time))
        dateBtn.setOnClickListener {
            val dlg = DatePickerDialog(
                this, themeId,
                DatePickerDialog.OnDateSetListener { _, y, m, d ->
                    cal.set(Calendar.YEAR, y); cal.set(Calendar.MONTH, m); cal.set(Calendar.DAY_OF_MONTH, d)
                    dateBtn.text = df.format(cal.time)
                },
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
            )
            dlg.datePicker.maxDate = System.currentTimeMillis()
            dlg.show()
        }
        timeBtn.setOnClickListener {
            TimePickerDialog(
                this, themeId,
                TimePickerDialog.OnTimeSetListener { _, h, mi ->
                    cal.set(Calendar.HOUR_OF_DAY, h); cal.set(Calendar.MINUTE, mi)
                    timeBtn.text = tf.format(cal.time)
                },
                cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true
            ).show()
        }

        box.addView(name)
        box.addView(size)
        box.addView(small("Date the bundle was bought (tap to change)"))
        box.addView(dateBtn)
        box.addView(small("Time the bundle was bought (tap to change)"))
        box.addView(timeBtn)

        AlertDialog.Builder(this, themeId)
            .setTitle("Set bundle")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Save") { _, _ ->
                val gb = size.text.toString().replace(',', '.').toFloatOrNull()
                if (gb == null || gb <= 0f) {
                    Toast.makeText(this, "Enter a bundle size", Toast.LENGTH_SHORT).show()
                } else if (cal.timeInMillis > System.currentTimeMillis() + 60_000L) {
                    Toast.makeText(this, "Purchase time cannot be in the future", Toast.LENGTH_SHORT).show()
                } else {
                    BundleStore.save(this, gb, cal.timeInMillis, name.text.toString().ifBlank { "Victor" })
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
