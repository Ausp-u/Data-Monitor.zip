package com.victor.datamonitor

import android.app.Activity
import android.app.AlertDialog
import android.app.AppOpsManager
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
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
    private val DAY = 24L * 60 * 60 * 1000

    private var BG = 0
    private var CARD = 0
    private var TEXT = 0
    private var MUTED = 0
    private var TRACK = 0
    private var ACCENT = 0
    private var STROKE = 0
    private var H1 = 0
    private var H2 = 0
    private var dark = false
    private var scale = 1.0f

    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    private lateinit var subtitle: TextView
    private lateinit var periodBar: LinearLayout
    private lateinit var bundleBtn: TextView
    private lateinit var bundleBar: LinearLayout
    private val bundlePills = ArrayList<Pair<TextView, Int>>()
    private lateinit var body: LinearLayout
    private val modeTabs = ArrayList<TabItem>()
    private val periodPills = ArrayList<Pair<TextView, Int>>()

    private val ui = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            if (mode == 0 && BundleStore.expiry(this@MainActivity) > 0L) load()
            ui.postDelayed(this, 60_000L)
        }
    }

    private var days = 0            // 0 = today, 7 = week, 30 = month, -1 = custom range
    private var mode = 0            // 0 = bundle, 1 = data, 2 = time, 3 = settings
    private var prevMode = 0
    private var showAllApps = false
    private var bundlePeriod = 0    // 0 = since bought, 1 = today, 7 = week, -1 = custom
    private var customStart = 0L
    private var customEnd = 0L

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, r: Int, outline: Int = 0) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(r).toFloat()
        if (outline != 0) setStroke(dp(1), outline)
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
        background = rounded(CARD, 20, if (dark) STROKE else 0)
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

    private fun stylePill(t: TextView, selected: Boolean) {
        t.background = rounded(if (selected) ACCENT else CARD, 22, if (!selected && dark) STROKE else 0)
        t.setTextColor(if (selected) WHITE else MUTED)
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
        val c = if (selected) ACCENT else WHITE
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
            BG = Color.parseColor("#081A52"); CARD = Color.parseColor("#12307A")
            TEXT = Color.parseColor("#EAF1FF"); MUTED = Color.parseColor("#9DB2E0")
            TRACK = Color.parseColor("#26408F"); ACCENT = Color.parseColor("#1E88E5")
            STROKE = Color.parseColor("#3366D9")
            H1 = Color.parseColor("#1E5BD8"); H2 = Color.parseColor("#0D3BA8")
        } else {
            BG = Color.parseColor("#F3F8F4"); CARD = WHITE
            TEXT = Color.parseColor("#1F2937"); MUTED = Color.parseColor("#6B7280")
            TRACK = Color.parseColor("#E3EAE5"); ACCENT = Color.parseColor("#12A04A")
            STROKE = 0
            H1 = Color.parseColor("#1DB954"); H2 = Color.parseColor("#0F9D58")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val now = System.currentTimeMillis()
        customStart = dayStart(now)
        customEnd = now
        loadSettings()
        buildUi()
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        when {
            mode >= 3 -> { mode = prevMode; load() }
            mode != 0 -> { mode = 0; load() }
            else -> super.onBackPressed()
        }
    }

    private fun openPage(page: Int) {
        if (mode == page) {
            mode = prevMode
        } else {
            if (mode < 3) prevMode = mode
            mode = page
        }
        load()
    }

    private fun buildUi() {
        window.statusBarColor = H1
        modeTabs.clear()
        periodPills.clear()
        bundlePills.clear()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(2))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(H1, H2))
        }
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, 0, 0, dp(12)) }
        }
        val logo = ImageView(this).apply {
            setImageResource(R.mipmap.ic_launcher)
            layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { setMargins(dp(2), 0, dp(10), 0) }
        }
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        }
        titles.addView(label("Data Monitor", 22f, WHITE, true))
        subtitle = label("Track \u00B7 Monitor \u00B7 Stay in Control", 12f, Color.parseColor("#E6F0FF")).apply {
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
            setAutoSizeTextTypeUniformWithConfiguration(8, 12, 1, TypedValue.COMPLEX_UNIT_SP)
        }
        titles.addView(subtitle)
        val bell = IconView(this, 4).apply {
            color = WHITE
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { setMargins(0, 0, dp(14), 0) }
            setOnClickListener { openPage(4) }
        }
        val gear = IconView(this, 3).apply {
            color = WHITE
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { setMargins(0, 0, dp(4), 0) }
            setOnClickListener { openPage(3) }
        }
        topRow.addView(logo)
        topRow.addView(titles)
        topRow.addView(bell)
        topRow.addView(gear)
        header.addView(topRow)

        val modeBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Bundle", "Data", "Time").forEachIndexed { i, n ->
            val t = tab(n, i) { mode = i; showAllApps = false; load() }
            modeTabs.add(t)
            modeBar.addView(t.box)
        }
        header.addView(modeBar)
        root.addView(header)

        root.addView(WaveView(
            this, H2, BG,
            if (dark) Color.parseColor("#3300D4FF") else Color.parseColor("#44FFFFFF")
        ).apply { layoutParams = LinearLayout.LayoutParams(MATCH, dp(34)) })

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(24))
        }
        periodBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, 0, 0, dp(14)) }
        }
        listOf("Today" to 0, "Week" to 7, "Month" to 30, "Custom" to -1).forEach { (n, d) ->
            val t = pill(n) {
                if (d == -1) rangeDialog(false) else { days = d; load() }
            }
            periodPills.add(Pair(t, d))
            periodBar.addView(t)
        }
        bundleBtn = pill("Set / change bundle") { bundleDialog() }.apply {
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, 0, 0, dp(10)) }
            background = rounded(ACCENT, 22)
            setTextColor(WHITE)
        }
        bundleBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, 0, 0, dp(14)) }
        }
        listOf("Since bought" to 0, "Today" to 1, "Week" to 7, "Custom" to -1).forEach { (n, p) ->
            val t = pill(n) {
                if (p == -1) rangeDialog(true) else { bundlePeriod = p; load() }
            }.apply {
                textSize = 13f * scale
                maxLines = 1
                if (p == 0) {
                    layoutParams = LinearLayout.LayoutParams(0, WRAP, 1.8f).apply { setMargins(dp(4), 0, dp(4), 0) }
                }
            }
            bundlePills.add(Pair(t, p))
            bundleBar.addView(t)
        }
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        content.addView(periodBar)
        content.addView(bundleBtn)
        content.addView(bundleBar)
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
        BundleJobService.schedule(this)
        MonitorService.ensure(this)
        try { LimitMonitor.check(this) } catch (e: Exception) { }
        load()
        ui.removeCallbacks(refresh)
        ui.postDelayed(refresh, 60_000L)
    }

    override fun onPause() {
        super.onPause()
        ui.removeCallbacks(refresh)
    }

    @Suppress("DEPRECATION")
    private fun hasAccess(): Boolean {
        val ops = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val m = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        return m == AppOpsManager.MODE_ALLOWED
    }

    // ---------- time helpers ----------

    private fun dayStart(ms: Long): Long = Calendar.getInstance().apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun periodStart(now: Long): Long = when (days) {
        -1 -> customStart
        0 -> dayStart(now)
        else -> now - days * DAY
    }

    private fun periodEnd(now: Long): Long = if (days == -1) minOf(customEnd, now) else now

    private fun rangeText(): String {
        val f = SimpleDateFormat("d MMM", Locale.getDefault())
        val fy = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
        return if (dayStart(customStart) == dayStart(customEnd)) fy.format(customStart)
        else "${f.format(customStart)} - ${fy.format(customEnd)}"
    }

    // ---------- building blocks ----------

    private fun iconFor(pkg: String?): Drawable {
        val pm = packageManager
        return try {
            if (pkg != null) pm.getApplicationIcon(pkg) else pm.defaultActivityIcon
        } catch (e: Exception) {
            pm.defaultActivityIcon
        }
    }

    private fun summary(title: String, big: String, color: Int, caption: String): LinearLayout {
        val c = card()
        c.addView(label(title, 13f, MUTED))
        c.addView(label(big, 36f, color, true).apply { setPadding(0, dp(4), 0, 0) })
        if (caption.isNotEmpty()) c.addView(label(caption, 13f, MUTED))
        return c
    }

    private fun appRows(title: String, items: List<AppUse>, fmt: (Long) -> String): LinearLayout {
        val c = card()
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(label(title, 16f, TEXT, true).apply {
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        })
        if (items.size > 5) {
            head.addView(label(if (showAllApps) "Show less" else "View All \u2192", 13f, ACCENT, true).apply {
                setPadding(dp(8), dp(6), 0, dp(6))
                setOnClickListener { showAllApps = !showAllApps; load() }
            })
        }
        c.addView(head)
        if (items.isEmpty()) {
            c.addView(label("Nothing recorded for this period yet.", 14f, MUTED).apply { setPadding(0, dp(10), 0, 0) })
            return c
        }
        val max = items.maxOf { it.value }.coerceAtLeast(1L)
        val shown = if (showAllApps) items.take(50) else items.take(5)
        for (item in shown) {
            val rowBox = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(12), 0, dp(2))
            }
            val iv = ImageView(this).apply {
                setImageDrawable(iconFor(item.pkg))
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { setMargins(0, 0, dp(12), 0) }
            }
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
            }
            val top = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 0, 0, dp(6))
            }
            top.addView(label(item.name, 14f, TEXT).apply {
                layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            top.addView(label(fmt(item.value), 14f, TEXT, true))
            val track = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                weightSum = 1000f
                background = rounded(TRACK, 6)
                layoutParams = LinearLayout.LayoutParams(MATCH, dp(8))
            }
            val w = maxOf(1, (item.value * 1000 / max).toInt())
            track.addView(View(this).apply {
                background = rounded(ACCENT, 6)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, w.toFloat())
            })
            col.addView(top)
            col.addView(track)
            rowBox.addView(iv)
            rowBox.addView(col)
            c.addView(rowBox)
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
                background = rounded(if (i == selected) ACCENT else TRACK, 22)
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
        c.addView(label("Real-time alerts", 13f, MUTED))
        c.addView(segmented(listOf("On", "Off"), if (sp.getBoolean("live", true)) 0 else 1) {
            sp.edit().putBoolean("live", it == 0).apply()
            if (it == 0) MonitorService.ensure(this) else MonitorService.stop(this)
            load()
        })
        c.addView(label("On keeps a small notification so alerts arrive within about a minute.", 12f, MUTED).apply {
            setPadding(0, 0, 0, dp(12))
        })
        c.addView(pill("Allow background running") { askBatteryExemption() }.apply {
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
            background = rounded(ACCENT, 22)
            setTextColor(WHITE)
        })
        c.addView(label("Recommended, so your phone does not stop the alerts.", 12f, MUTED).apply {
            setPadding(0, dp(8), 0, dp(14))
        })
        c.addView(label("Press the phone's Back button to return to the previous page.", 12f, MUTED))
        return c
    }

    // ---------- main screen ----------

    private fun load() {
        modeTabs.forEachIndexed { i, t -> styleTab(t, mode < 3 && i == mode) }
        periodPills.forEach { (t, d) -> stylePill(t, d == days) }
        bundlePills.forEach { (t, p) -> stylePill(t, p == bundlePeriod) }
        periodBar.visibility = if (mode == 1 || mode == 2) View.VISIBLE else View.GONE
        bundleBtn.visibility = if (mode == 0) View.VISIBLE else View.GONE
        bundleBar.visibility = if (mode == 0 && BundleStore.isSet(this)) View.VISIBLE else View.GONE
        body.removeAllViews()

        if (mode >= 3) {
            periodBar.visibility = View.GONE
            bundleBtn.visibility = View.GONE
            bundleBar.visibility = View.GONE
            if (mode == 3) body.addView(settingsCard()) else addLimitsPage()
            return
        }

        if (!hasAccess()) {
            periodBar.visibility = View.GONE
            bundleBtn.visibility = View.GONE
            bundleBar.visibility = View.GONE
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
        val periodLabel = when (days) { 0 -> "today"; 7 -> "last 7 days"; 30 -> "last 30 days"; else -> rangeText() }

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
                    val used = BundleStore.usedSince(this, now)
                    val pct = (used * 100.0 / size).toInt()
                    val color = when {
                        pct >= 90 -> RED
                        pct >= 75 -> ORANGE
                        pct >= 50 -> BLUE
                        else -> GREEN
                    }
                    if (pct >= 80) {
                        val warn = card().apply {
                            background = rounded(if (dark) Color.parseColor("#4A1F28") else Color.parseColor("#FDECEA"), 16)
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
                    body.addView(g)
                    val expiry = BundleStore.expiry(this)
                    if (expiry > 0L) body.addView(expiryCard(start, expiry, now))
                    if (bundlePeriod != 0) {
                        val s = when (bundlePeriod) { 1 -> dayStart(now); 7 -> now - 7 * DAY; else -> customStart }
                        val e = if (bundlePeriod == -1) minOf(customEnd, now) else now
                        val lbl = when (bundlePeriod) { 1 -> "today"; 7 -> "last 7 days"; else -> rangeText() }
                        body.addView(summary("Mobile data ($lbl)", DataStats.fmt(DataStats.total(this, s, e)), BLUE, ""))
                        body.addView(appRows("Usage by app", DataStats.byApp(this, s, e)) { DataStats.fmt(it) })
                    } else {
                        body.addView(appRows("Bundle usage by app", BundleStore.appsSince(this, now)) { DataStats.fmt(it) })
                    }
                }
            }
            1 -> {
                val start = periodStart(now)
                val end = periodEnd(now)
                val total = DataStats.total(this, start, end)
                body.addView(summary("Mobile data ($periodLabel)", DataStats.fmt(total), GREEN, ""))
                body.addView(appRows("Data by app", DataStats.byApp(this, start, end)) { DataStats.fmt(it) })
            }
            else -> {
                val start = periodStart(now)
                val end = periodEnd(now)
                val rows = TimeStats.byApp(this, start, end)
                val totalTime = minOf(rows.sumOf { it.value }, maxOf(0L, end - start))
                body.addView(summary("Screen time ($periodLabel)", fmtTime(totalTime), BLUE, ""))
                body.addView(appRows("Time by app", rows) { fmtTime(it) })
            }
        }
    }

    // ---------- dialogs ----------

    private val themeId: Int
        get() = if (dark) android.R.style.Theme_DeviceDefault_Dialog_Alert
        else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
    private val dlgText: Int
        get() = if (dark) Color.parseColor("#E8EEF6") else Color.parseColor("#1F2937")
    private val dlgBtn: Int
        get() = if (dark) Color.parseColor("#3A4658") else Color.parseColor("#E8EDF3")

    private fun smallLabel(s: String) = TextView(this).apply {
        text = s
        textSize = 13f
        setTextColor(dlgText)
        setPadding(0, dp(14), 0, dp(4))
    }

    private fun dialogButton(s: String) = TextView(this).apply {
        text = s
        textSize = 16f
        gravity = Gravity.CENTER
        setTextColor(dlgText)
        setTypeface(typeface, Typeface.BOLD)
        background = rounded(dlgBtn, 12)
        setPadding(0, dp(12), 0, dp(12))
        layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
    }

    private fun pickDate(cal: Calendar, onSet: () -> Unit) {
        val dlg = DatePickerDialog(
            this, themeId,
            DatePickerDialog.OnDateSetListener { _, y, m, d ->
                cal.set(Calendar.YEAR, y); cal.set(Calendar.MONTH, m); cal.set(Calendar.DAY_OF_MONTH, d)
                onSet()
            },
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
        )
        dlg.datePicker.maxDate = System.currentTimeMillis()
        dlg.show()
    }

    private fun rangeDialog(forBundle: Boolean) {
        val from = Calendar.getInstance().apply { timeInMillis = customStart }
        val to = Calendar.getInstance().apply { timeInMillis = minOf(customEnd, System.currentTimeMillis()) }
        val df = SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault())

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val fromBtn = dialogButton(df.format(from.time))
        val toBtn = dialogButton(df.format(to.time))
        fun refresh() {
            fromBtn.text = df.format(from.time)
            toBtn.text = df.format(to.time)
        }
        fun preset(fromBack: Int, toBack: Int) {
            val now = System.currentTimeMillis()
            from.timeInMillis = now - fromBack * DAY
            to.timeInMillis = now - toBack * DAY
            refresh()
        }
        fun presetPill(txt: String, fb: Int, tb: Int) = pill(txt) { preset(fb, tb) }.apply {
            background = rounded(dlgBtn, 12)
            setTextColor(dlgText)
            textSize = 12f
        }
        val presets = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        presets.addView(presetPill("Yesterday", 1, 1))
        presets.addView(presetPill("Last 2 days", 1, 0))
        presets.addView(presetPill("Last 3 days", 2, 0))

        fromBtn.setOnClickListener { pickDate(from) { refresh() } }
        toBtn.setOnClickListener { pickDate(to) { refresh() } }

        box.addView(smallLabel("Quick choices"))
        box.addView(presets)
        box.addView(smallLabel("From date (tap to change)"))
        box.addView(fromBtn)
        box.addView(smallLabel("To date (tap to change)"))
        box.addView(toBtn)

        AlertDialog.Builder(this, themeId)
            .setTitle("Choose a period")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Show") { _, _ ->
                val a = dayStart(from.timeInMillis)
                val b = dayStart(to.timeInMillis) + DAY - 1
                if (b < a) {
                    Toast.makeText(this, "The end date is before the start date", Toast.LENGTH_SHORT).show()
                } else {
                    customStart = a
                    customEnd = b
                    if (forBundle) bundlePeriod = -1 else days = -1
                    load()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun fmtLeft(ms: Long): String {
        val d = ms / DAY
        val h = (ms % DAY) / 3_600_000L
        val m = (ms % 3_600_000L) / 60_000L
        return when {
            d > 0 -> "${d}d ${h}h ${m}m"
            h > 0 -> "${h}h ${m}m"
            else -> "${m}m"
        }
    }

    private fun expiryCard(start: Long, expiry: Long, now: Long): LinearLayout {
        val left = expiry - now
        val total = (expiry - start).coerceAtLeast(1L)
        val ratio = (left.toDouble() / total).coerceIn(0.0, 1.0)
        val state = when {
            left < DAY -> 2
            ratio < 0.34 -> 1
            else -> 0
        }
        fun cols(vararg hex: String) = IntArray(3) { Color.parseColor(hex[it]) }
        val main = cols("#12A04A", "#FB8C00", "#E5534B")[state]
        val bg = (if (dark) cols("#103B2A", "#3F2E10", "#4A1F28") else cols("#E6F7EC", "#FFF1DC", "#FDE8E6"))[state]
        val border = (if (dark) cols("#1E6B47", "#7A5A1A", "#8A3640") else cols("#BFE6CC", "#F6D3A0", "#F3B9B3"))[state]
        val trackCol = (if (dark) cols("#1B5A40", "#5A4217", "#6A2A33") else cols("#CBEBD6", "#F9DFB8", "#F7CFCB"))[state]
        val sub = if (dark) MUTED else cols("#3D6B4F", "#8A5A12", "#8E2F29")[state]

        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(bg, 16, border)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, 0, 0, dp(14)) }
        }

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val circle = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(main)
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { setMargins(0, 0, dp(10), 0) }
        }
        circle.addView(IconView(this, 5).apply {
            color = WHITE
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
        })
        head.addView(circle)
        head.addView(label(if (left <= 0L) "Bundle expired" else "Bundle expires in", 13f, sub).apply {
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        })
        val periodDays = Math.round((expiry - start).toDouble() / DAY).toInt()
        val chipText = when (periodDays) { 1 -> "Day"; 7 -> "Week"; 30 -> "Month"; else -> "Custom" }
        head.addView(label(chipText, 12f, main, true).apply {
            background = rounded(if (dark) CARD else WHITE, 12)
            setPadding(dp(12), dp(4), dp(12), dp(4))
        })
        c.addView(head)

        c.addView(label(if (left <= 0L) "Expired" else fmtLeft(left), 26f, main, true).apply {
            setPadding(0, dp(10), 0, dp(10))
        })
        val track = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 1000f
            background = rounded(trackCol, 6)
            layoutParams = LinearLayout.LayoutParams(MATCH, dp(8))
        }
        track.addView(View(this).apply {
            background = rounded(main, 6)
            layoutParams = LinearLayout.LayoutParams(0, MATCH, maxOf(1f, (ratio * 1000).toFloat()))
        })
        c.addView(track)
        val df = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault())
        c.addView(label("Expires ${df.format(expiry)}", 12f, sub).apply { setPadding(0, dp(8), 0, 0) })
        return c
    }

    private fun bundleDialog() {
        val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, -3) }
        val df = SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault())
        val tf = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dfFull = SimpleDateFormat("EEE, d MMM yyyy, HH:mm", Locale.getDefault())
        val expiryDays = listOf(1L, 7L, 30L)
        var expiryIdx = 1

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
        }
        val dateBtn = dialogButton(df.format(cal.time))
        val timeBtn = dialogButton(tf.format(cal.time))
        val expiryText = smallLabel("")
        fun updateExpiry() {
            expiryText.text = "Expires " + dfFull.format(cal.timeInMillis + expiryDays[expiryIdx] * DAY)
        }
        updateExpiry()
        dateBtn.setOnClickListener { pickDate(cal) { dateBtn.text = df.format(cal.time); updateExpiry() } }
        timeBtn.setOnClickListener {
            TimePickerDialog(
                this, themeId,
                TimePickerDialog.OnTimeSetListener { _, h, mi ->
                    cal.set(Calendar.HOUR_OF_DAY, h); cal.set(Calendar.MINUTE, mi)
                    timeBtn.text = tf.format(cal.time)
                    updateExpiry()
                },
                cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true
            ).show()
        }

        val nowBtn = dialogButton("Reset to 3 minutes ago").apply {
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, dp(12), 0, 0) }
            setOnClickListener {
                cal.timeInMillis = System.currentTimeMillis() - 3 * 60_000L
                dateBtn.text = df.format(cal.time)
                timeBtn.text = tf.format(cal.time)
                updateExpiry()
            }
        }

        val expirySwitch = Switch(this)
        val expiryRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(18), 0, 0)
        }
        val expiryTitles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        }
        expiryTitles.addView(TextView(this).apply {
            text = "Bundle expires"
            textSize = 15f
            setTextColor(dlgText)
            setTypeface(typeface, Typeface.BOLD)
        })
        expiryTitles.addView(TextView(this).apply {
            text = "Optional"
            textSize = 12f
            setTextColor(dlgText)
        })
        expiryRow.addView(expiryTitles)
        expiryRow.addView(expirySwitch)

        val expiryBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        expiryBox.addView(smallLabel("Expires after"))
        expiryBox.addView(choiceRow(listOf("Day", "Week", "Month"), expiryIdx) {
            expiryIdx = it
            updateExpiry()
        })
        expiryBox.addView(expiryText)
        expirySwitch.setOnCheckedChangeListener { _, on ->
            expiryBox.visibility = if (on) View.VISIBLE else View.GONE
        }

        box.addView(name)
        box.addView(size)
        box.addView(smallLabel("Date the bundle was bought (tap to change)"))
        box.addView(dateBtn)
        box.addView(smallLabel("Time the bundle was bought (tap to change)"))
        box.addView(timeBtn)
        box.addView(smallLabel("Starts 3 minutes before now. Tap to change."))
        box.addView(nowBtn)
        box.addView(expiryRow)
        box.addView(expiryBox)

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
                    val expMs = if (expirySwitch.isChecked) cal.timeInMillis + expiryDays[expiryIdx] * DAY else 0L
                    BundleStore.save(this, gb, cal.timeInMillis, name.text.toString().trim().ifBlank { "Victor" }, expMs)
                    BundleJobService.schedule(this)
                    MonitorService.ensure(this)
                    load()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun askBatteryExemption() {
        try {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            })
        } catch (e: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (e2: Exception) { }
        }
    }

    // ---------- limits ----------

    private fun addLimitsPage() {
        val intro = card()
        intro.addView(label("Usage limits", 18f, TEXT, true))
        intro.addView(label(
            "Get a reminder when an app uses too much data or time. You are warned at 80% and again when the limit is reached.",
            13f, MUTED
        ).apply { setPadding(0, dp(6), 0, dp(12)) })
        intro.addView(pill("Add a limit") { limitDialog() }.apply {
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
            background = rounded(ACCENT, 22)
            setTextColor(WHITE)
        })
        body.addView(intro)

        val list = LimitStore.all(this)
        if (list.isEmpty()) {
            val c = card()
            c.addView(label("No limits yet", 16f, TEXT, true))
            c.addView(label("Example: WhatsApp, Data, Daily, 200 MB.", 13f, MUTED).apply { setPadding(0, dp(6), 0, 0) })
            body.addView(c)
        } else {
            val now = System.currentTimeMillis()
            for (l in list) body.addView(limitCard(l, now))
        }
    }

    private fun limitCard(l: Limit, now: Long): LinearLayout {
        val c = card()
        val used = LimitMonitor.used(this, l, LimitMonitor.windowStart(l.period, now), now)
        val ratio = used.toDouble() / l.amount.coerceAtLeast(1L)
        val color = when {
            ratio >= 1.0 -> RED
            ratio >= 0.8 -> ORANGE
            ratio >= 0.6 -> YELLOW
            else -> GREEN
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(ImageView(this).apply {
            setImageDrawable(iconFor(l.pkg))
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { setMargins(0, 0, dp(12), 0) }
        })
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        }
        col.addView(label(l.name, 15f, TEXT, true))
        val kindName = if (l.kind == 0) "Data" else "Time"
        col.addView(label("$kindName - ${LimitMonitor.periodNames[l.period]}", 12f, MUTED))
        row.addView(col)
        row.addView(label("Delete", 13f, RED, true).apply {
            setPadding(dp(10), dp(8), 0, dp(8))
            setOnClickListener { confirmDelete(l) }
        })
        c.addView(row)
        val pct = (ratio * 100).toInt()
        c.addView(label(
            "${LimitMonitor.fmtAmount(l.kind, used)} of ${LimitMonitor.fmtAmount(l.kind, l.amount)} ($pct%)",
            14f, color, true
        ).apply { setPadding(0, dp(12), 0, dp(6)) })
        val track = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 1000f
            background = rounded(TRACK, 6)
            layoutParams = LinearLayout.LayoutParams(MATCH, dp(8))
        }
        val w = maxOf(1f, minOf(1000f, (ratio * 1000).toFloat()))
        track.addView(View(this).apply {
            background = rounded(color, 6)
            layoutParams = LinearLayout.LayoutParams(0, MATCH, w)
        })
        c.addView(track)
        return c
    }

    private fun confirmDelete(l: Limit) {
        AlertDialog.Builder(this, themeId)
            .setTitle("Delete this limit?")
            .setMessage(l.name)
            .setPositiveButton("Delete") { _, _ ->
                LimitStore.remove(this, l.id)
                load()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun chooseApp(onPick: (String?, String) -> Unit) {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
            .map { Pair(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .distinctBy { it.second }
            .sortedBy { it.first.lowercase() }
        val names = arrayOf("All apps (total)") + apps.map { it.first }
        AlertDialog.Builder(this, themeId)
            .setTitle("Choose app")
            .setItems(names) { _, i ->
                if (i == 0) onPick(null, "All apps (total)") else onPick(apps[i - 1].second, apps[i - 1].first)
            }
            .show()
    }

    private fun choiceRow(options: List<String>, initial: Int, onChange: (Int) -> Unit): LinearLayout {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val pills = ArrayList<TextView>()
        fun restyle(sel: Int) {
            pills.forEachIndexed { i, t ->
                t.background = rounded(if (i == sel) ACCENT else dlgBtn, 12)
                t.setTextColor(if (i == sel) WHITE else dlgText)
            }
        }
        options.forEachIndexed { i, n ->
            val t = pill(n) { restyle(i); onChange(i) }.apply { textSize = 13f }
            pills.add(t)
            row.addView(t)
        }
        restyle(initial)
        return row
    }

    private fun limitDialog() {
        var kind = 0
        var period = 0
        var unit = 0
        var selPkg: String? = null
        var selName = "All apps (total)"

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val unitHolder = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1.5f)
        }
        fun buildUnit() {
            unitHolder.removeAllViews()
            val opts = if (kind == 0) listOf("MB", "GB") else listOf("Min", "Hours")
            unit = 0
            unitHolder.addView(choiceRow(opts, 0) { unit = it }.apply {
                layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
            })
        }
        buildUnit()

        val appBtn = dialogButton(selName)
        appBtn.setOnClickListener {
            chooseApp { pk, nm ->
                selPkg = pk
                selName = nm
                appBtn.text = nm
            }
        }
        val amountEt = EditText(this).apply {
            hint = "e.g. 200"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        }
        val amountRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        amountRow.addView(amountEt)
        amountRow.addView(unitHolder)

        box.addView(smallLabel("What to limit"))
        box.addView(choiceRow(listOf("Data", "Time"), 0) { kind = it; buildUnit() })
        box.addView(smallLabel("Period"))
        box.addView(choiceRow(listOf("Daily", "Weekly", "Monthly"), 0) { period = it })
        box.addView(smallLabel("App (tap to choose)"))
        box.addView(appBtn)
        box.addView(smallLabel("Limit"))
        box.addView(amountRow)

        AlertDialog.Builder(this, themeId)
            .setTitle("Add a limit")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Save") { _, _ ->
                val v = amountEt.text.toString().replace(',', '.').toDoubleOrNull()
                if (v == null || v <= 0.0) {
                    Toast.makeText(this, "Enter an amount", Toast.LENGTH_SHORT).show()
                } else {
                    val amount = if (kind == 0) {
                        (v * (if (unit == 0) 1e6 else 1e9)).toLong()
                    } else {
                        (v * (if (unit == 0) 60_000.0 else 3_600_000.0)).toLong()
                    }
                    val nm = if (selPkg == null) (if (kind == 0) "All apps" else "Screen time") else selName
                    LimitStore.add(this, Limit(System.currentTimeMillis().toString(), kind, period, selPkg, nm, amount))
                    BundleJobService.schedule(this)
                    MonitorService.ensure(this)
                    try { LimitMonitor.check(this) } catch (e: Exception) { }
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
