package com.nihilshell.launcher.home

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.Usage
import com.nihilshell.launcher.ui.KeyButton
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.mono
import com.nihilshell.launcher.ui.rounded
import com.nihilshell.launcher.ui.text
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.concurrent.Executors

/**
 * Screen time, as the phone's own: a week of 7 × 24 dots, lighter the longer the screen was on in that hour,
 * and today's total. Read on the phone from when Android says the screen went on and off, with usage access,
 * asked for by its key (or given by Shizuku or tools/phone grant); while in sight, every 5 minutes at most.
 */
class UsageWidget(context: Context, name: String) : Widget(context, name) {
    private val main = Handler(Looper.getMainLooper())
    private val locale = context.resources.configuration.locales[0]
    private var shown = false
    private var read = 0L

    private val total = context.text("", Nihil.Text.HEADING, Nihil.INK, Nihil.fonts(context).dot)
    private val grid = Grid(context)
    private val allow = KeyButton(context, context.getString(R.string.usage_allow)).apply {
        visibility = View.GONE
        setOnClickListener {
            val own = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:" + context.packageName))
            runCatching { context.startActivity(own) }.onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } }
        }
    }
    private val card = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(Nihil.VOID, context.dp(Nihil.Radius.DRAWER), context.dp(1), Nihil.LINE)
        setPadding(context.dp(20), context.dp(18), context.dp(20), context.dp(18))
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(context.mono(context.getString(R.string.usage_today)), llp(0, WRAP, 1f))
            addView(total, llp(WRAP, WRAP))
        }
        addView(head, llp(MATCH, WRAP))
        addView(grid, llp(MATCH, WRAP).apply { topMargin = context.dp(12) })
        addView(allow, llp(WRAP, WRAP).apply { topMargin = context.dp(12) })
    }

    override val view: FrameLayout = FrameLayout(context).apply {
        addView(card, FrameLayout.LayoutParams(MATCH, WRAP))
    }

    override val node: View get() = card

    override fun outline(out: android.graphics.Rect) = out.set(card.left, card.top, card.right, card.bottom)

    override fun solidAt(x: Float, y: Float): Boolean = x >= card.left && x < card.right && y >= card.top && y < card.bottom

    override fun arranging(on: Boolean) {
        allow.isEnabled = !on
    }

    private val tick = object : Runnable {
        override fun run() {
            load(force = true)
            if (shown) main.postDelayed(this, EVERY)
        }
    }

    override fun onShown() {
        shown = true
        load(force = false)
        main.removeCallbacks(tick)
        main.postDelayed(tick, EVERY)
    }

    override fun onHidden() {
        shown = false
        main.removeCallbacks(tick)
    }

    @Suppress("DEPRECATION")
    private fun allowed(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
    }

    private fun load(force: Boolean) {
        val ok = allowed()
        allow.visibility = if (ok) View.GONE else View.VISIBLE
        grid.visibility = if (ok) View.VISIBLE else View.GONE
        if (!ok) {
            total.text = "--"
            return
        }
        val now = System.currentTimeMillis()
        if (!force && now - read < EVERY) return
        read = now
        val zone = ZoneId.systemDefault()
        val stats = context.getSystemService(UsageStatsManager::class.java) ?: return
        worker.execute {
            val week = runCatching {
                val from = now - 8L * 24 * 3600 * 1000
                val events = stats.queryEvents(from, now)
                val changes = ArrayList<Usage.Change>()
                val e = UsageEvents.Event()
                while (events.hasNextEvent()) {
                    events.getNextEvent(e)
                    when (e.eventType) {
                        UsageEvents.Event.SCREEN_INTERACTIVE -> changes += Usage.Change(e.timeStamp, true)
                        UsageEvents.Event.SCREEN_NON_INTERACTIVE -> changes += Usage.Change(e.timeStamp, false)
                    }
                }
                Usage.week(changes, now, zone)
            }.getOrNull()
            main.post {
                if (week == null) return@post
                total.text = Usage.said(week.today, { h, m -> context.getString(R.string.usage_hours, h, m) }) { m -> context.getString(R.string.usage_minutes, m) }
                grid.set(week, locale)
                card.contentDescription = context.getString(R.string.widget_usage) + ", " + context.getString(R.string.usage_today) + ", " + total.text
            }
        }
    }

    /** The week: a row a day, the oldest first, its narrow name and 24 dots, lighter the longer that hour was on. */
    private class Grid(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val words = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Nihil.fonts(context).mono
            textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, Nihil.Text.LABEL, context.resources.displayMetrics)
            color = Nihil.MUTED
        }
        private val row = context.dp(14)
        private val name = context.dp(22)
        private var week: Usage.Week? = null
        private var names: List<String> = emptyList()

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        fun set(week: Usage.Week, locale: java.util.Locale) {
            this.week = week
            names = week.days.indices.map { week.first.plusDays(it.toLong()).dayOfWeek.getDisplayName(TextStyle.NARROW_STANDALONE, locale).uppercase(locale) }
            requestLayout()
            invalidate()
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            setMeasuredDimension(getDefaultSize(suggestedMinimumWidth, widthMeasureSpec), resolveSize(row * 7, heightMeasureSpec))
        }

        override fun onDraw(canvas: Canvas) {
            val w = week ?: return
            val pitch = (width - name) / 24f
            val r = minOf(pitch, row.toFloat()) * 0.3f
            val metrics = words.fontMetrics
            for ((d, day) in w.days.withIndex()) {
                val cy = row * d + row / 2f
                canvas.drawText(names.getOrElse(d) { "" }, 0f, cy - (metrics.ascent + metrics.descent) / 2, words)
                for (h in 0 until 24) {
                    val part = (day[h] / 60f).coerceIn(0f, 1f)
                    paint.color = if (part <= 0f) Nihil.OFF else blend(part)
                    canvas.drawCircle(name + pitch * h + pitch / 2, cy, if (part <= 0f) r * 0.6f else r, paint)
                }
            }
        }

        // From the faint grey of a minute to ink for a whole hour.
        private fun blend(part: Float): Int {
            val from = Nihil.FAINT
            val to = Nihil.INK
            fun mix(a: Int, b: Int) = (a + (b - a) * part).toInt()
            return android.graphics.Color.rgb(
                mix(android.graphics.Color.red(from), android.graphics.Color.red(to)),
                mix(android.graphics.Color.green(from), android.graphics.Color.green(to)),
                mix(android.graphics.Color.blue(from), android.graphics.Color.blue(to)),
            )
        }
    }

    private companion object {
        val worker = Executors.newSingleThreadExecutor { Thread(it, "usage widget").apply { isDaemon = true } }
        const val EVERY = 5 * 60 * 1000L
    }
}
