package com.nihilshell.launcher.home

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.Agenda
import com.nihilshell.launcher.ui.KeyButton
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.mono
import com.nihilshell.launcher.ui.rounded
import com.nihilshell.launcher.ui.text
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import java.util.concurrent.Executors

/**
 * The phone's calendar, as the desktop's: the month with a dot under the days that have something and today
 * in an ink circle, and what comes next, as many rows as its box holds whole. From the calendars Android
 * shows, read on the phone with READ_CALENDAR, asked for by its key; read again while in sight when they
 * change, and each minute for what's on now. A tap opens the phone's calendar at today.
 */
class CalendarWidget(context: Context, name: String, private val host: Host) : Widget(context, name) {
    private val main = Handler(Looper.getMainLooper())
    private val locale: Locale = context.resources.configuration.locales[0]
    private var shown = false
    private var arranged = false
    private var events: List<Agenda.Event> = emptyList()
    private var asked = 0

    private val title = context.mono()
    private val grid = MonthGrid(context)
    private val rows = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val allow = KeyButton(context, context.getString(R.string.calendar_allow)).apply {
        visibility = View.GONE
        setOnClickListener { host.askCalendar() }
    }
    private val card = object : LinearLayout(context) {
        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (h != oldh) post { paintRows() }
        }
    }.apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(Nihil.VOID, context.dp(Nihil.Radius.DRAWER), context.dp(1), Nihil.LINE)
        setPadding(context.dp(20), context.dp(18), context.dp(20), context.dp(18))
        addView(title, llp(MATCH, WRAP))
        addView(grid, llp(MATCH, WRAP).apply { topMargin = context.dp(4) })
        addView(rows, llp(MATCH, 0, 1f).apply { topMargin = context.dp(6) })
        addView(allow, llp(WRAP, WRAP).apply { topMargin = context.dp(6) })
        isClickable = true
        isFocusable = true
        setOnClickListener { if (!arranged) open() }
    }

    override val view: FrameLayout = FrameLayout(context).apply {
        addView(card, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    override val node: View get() = card

    override fun arranging(on: Boolean) {
        arranged = on
        allow.isEnabled = !on
    }

    private val observer = object : ContentObserver(main) {
        override fun onChange(selfChange: Boolean) = read()
    }

    private val minute = object : Runnable {
        override fun run() {
            paint()
            if (shown) main.postDelayed(this, MINUTE)
        }
    }

    init {
        live += this
    }

    override fun onShown() {
        shown = true
        read()
        if (permitted()) runCatching { context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer) }
        main.removeCallbacks(minute)
        main.postDelayed(minute, MINUTE)
    }

    override fun onHidden() {
        shown = false
        main.removeCallbacks(minute)
        runCatching { context.contentResolver.unregisterContentObserver(observer) }
    }

    private fun permitted() = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    private fun open() {
        val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").let { ContentUris.appendId(it, System.currentTimeMillis()) }.build()
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    // From the first day the month shows to two months on, the calendars Android shows, on a thread.
    private fun read() {
        if (!permitted()) {
            events = emptyList()
            return paint()
        }
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val first = today.withDayOfMonth(1).minusDays(7)
        val from = first.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = today.plusMonths(2).atStartOfDay(zone).toInstant().toEpochMilli()
        val resolver = context.contentResolver
        val job = ++asked
        worker.execute {
            val read = runCatching {
                val projection = arrayOf(
                    CalendarContract.Instances.TITLE,
                    CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.END,
                    CalendarContract.Instances.ALL_DAY,
                    CalendarContract.Instances.VISIBLE,
                )
                val out = ArrayList<Agenda.Event>()
                CalendarContract.Instances.query(resolver, projection, from, to)?.use { c ->
                    while (c.moveToNext()) {
                        if (c.getInt(4) != 1) continue
                        out += Agenda.fromAndroid(c.getString(0).orEmpty().trim(), c.getInt(3) == 1, c.getLong(1), c.getLong(2), zone)
                    }
                }
                out.sortedWith(compareBy({ it.start }, { it.end }))
            }.getOrDefault(emptyList())
            main.post {
                if (job != asked) return@post
                events = read
                paint()
            }
        }
    }

    private fun paint() {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val month = today.month.getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) }
        title.text = "$month ${today.year}"
        val first = WeekFields.of(locale).firstDayOfWeek.value
        grid.set(Agenda.month(today.year, today.monthValue, first), today.dayOfMonth, Agenda.busy(events, today.year, today.monthValue, zone), first, locale)
        val permitted = permitted()
        allow.visibility = if (permitted) View.GONE else View.VISIBLE
        rows.visibility = if (permitted) View.VISIBLE else View.GONE
        paintRows()
    }

    // What comes next, as many rows as the box holds whole: none is cut by the frame.
    private fun paintRows() {
        if (rows.visibility != View.VISIBLE) return
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis() / 1000
        val probe = row()
        probe.first.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val each = probe.first.measuredHeight + context.dp(GAP)
        val fit = if (rows.height <= 0) 0 else ((rows.height + context.dp(GAP)) / each)
        val next = Agenda.upcoming(events, now, fit)
        val wanted = if (next.isEmpty()) minOf(1, fit) else next.size
        while (rows.childCount > wanted) rows.removeViewAt(rows.childCount - 1)
        while (rows.childCount < wanted) {
            val (time, what) = row()
            val line = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(time, llp(context.dp(WHEN), WRAP).apply { marginEnd = context.dp(12) })
                addView(what, llp(0, WRAP, 1f))
            }
            rows.addView(line, llp(MATCH, WRAP).apply { if (rows.childCount > 0) topMargin = context.dp(GAP) })
        }
        val words = words()
        for (i in 0 until wanted) {
            val line = rows.getChildAt(i) as LinearLayout
            val time = line.getChildAt(0) as TextView
            val what = line.getChildAt(1) as TextView
            if (next.isEmpty()) {
                time.visibility = View.GONE
                what.text = context.getString(R.string.cal_nothing)
                what.setTextColor(Nihil.MUTED)
            } else {
                val e = next[i]
                time.visibility = View.VISIBLE
                time.text = Agenda.whenSaid(e, now, zone, words)
                what.text = e.title.ifEmpty { context.getString(R.string.cal_untitled) }
                what.setTextColor(Nihil.INK)
            }
        }
        card.contentDescription = listOf(label(), title.text).plus(next.map { Agenda.whenSaid(it, now, zone, words) + ", " + it.title }).joinToString()
    }

    private fun row(): Pair<TextView, TextView> {
        val time = context.text("", Nihil.Text.CAPTION, Nihil.DIM).apply { maxLines = 1 }
        val what = context.text("", Nihil.Text.CAPTION, Nihil.INK).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        return time to what
    }

    private fun words() = object : Agenda.Words {
        override val now = context.getString(R.string.cal_now)
        override val today = context.getString(R.string.cal_today)
        override val tomorrow = context.getString(R.string.cal_tomorrow)
        override fun todayAt(time: String) = context.getString(R.string.cal_today_at, time)
        override fun tomorrowAt(time: String) = context.getString(R.string.cal_tomorrow_at, time)
        override fun day(date: LocalDate) =
            DateTimeFormatter.ofPattern("EEE d", locale).format(date).replace(".", "").replaceFirstChar { it.titlecase(locale) }
    }

    /** The month: the week's days, and six weeks with today in an ink circle and a dot under the busy days. */
    private class MonthGrid(context: Context) : View(context) {
        private val fonts = Nihil.fonts(context)
        private val number = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.sans
            textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, Nihil.Text.CAPTION, context.resources.displayMetrics)
            textAlign = Paint.Align.CENTER
        }
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
        private val head = context.dp(18)
        // 34 a week: today's circle keeps 3 dp from the dot under it and 5 from the one of the week before.
        private val cell = context.dp(34)
        private var days: List<Agenda.Day> = emptyList()
        private var today = 0
        private var busy: Set<Int> = emptySet()
        private var names: List<String> = emptyList()

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        fun set(days: List<Agenda.Day>, today: Int, busy: Set<Int>, first: Int, locale: Locale) {
            this.days = days
            this.today = today
            this.busy = busy
            names = (0 until 7).map { i ->
                java.time.DayOfWeek.of(((first - 1 + i) % 7) + 1).getDisplayName(TextStyle.NARROW_STANDALONE, locale).uppercase(locale)
            }
            invalidate()
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            setMeasuredDimension(getDefaultSize(suggestedMinimumWidth, widthMeasureSpec), resolveSize(head + 6 * cell, heightMeasureSpec))
        }

        override fun onDraw(canvas: Canvas) {
            if (days.size < 42) return
            val w = width / 7f
            val metrics = number.fontMetrics
            val middle = -(metrics.ascent + metrics.descent) / 2
            number.color = Nihil.MUTED
            for ((i, n) in names.withIndex()) canvas.drawText(n, w * i + w / 2, head / 2f + middle, number)
            // A sixth week of nothing but the next month isn't drawn, and keeps its room.
            val weeks = if (days[35].inMonth) 6 else 5
            val ring = context.dp(11f)
            val small = context.dp(2f)
            for (i in 0 until weeks * 7) {
                val day = days[i]
                val cx = w * (i % 7) + w / 2
                val cy = head + cell * (i / 7) + cell / 2f - context.dp(3f)
                val isToday = day.inMonth && day.d == today
                if (isToday) {
                    dot.color = Nihil.INK
                    canvas.drawCircle(cx, cy, ring, dot)
                }
                number.color = when {
                    isToday -> Nihil.VOID
                    day.inMonth -> Nihil.INK
                    else -> Nihil.MUTED
                }
                canvas.drawText(day.d.toString(), cx, cy + middle, number)
                if (day.inMonth && day.d in busy) {
                    dot.color = Nihil.DIM
                    canvas.drawCircle(cx, head + cell * (i / 7 + 1) - context.dp(2f) - small, small, dot)
                }
            }
        }
    }

    companion object {
        private val worker = Executors.newSingleThreadExecutor { Thread(it, "calendar widget").apply { isDaemon = true } }
        private val live = java.util.Collections.newSetFromMap(java.util.WeakHashMap<CalendarWidget, Boolean>())
        private const val GAP = 6
        private const val WHEN = 96
        private const val MINUTE = 60_000L

        /** The calendar was allowed or refused: the widgets read again. */
        fun permissionChanged() {
            for (w in live.toList()) {
                if (w.shown) {
                    w.onHidden()
                    w.onShown()
                } else {
                    w.paint()
                }
            }
        }
    }
}
