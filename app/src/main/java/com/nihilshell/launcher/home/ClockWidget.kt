package com.nihilshell.launcher.home

import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.Apps
import com.nihilshell.launcher.core.Fit
import com.nihilshell.launcher.core.Home
import com.nihilshell.launcher.core.IconStyle
import com.nihilshell.launcher.ui.EASE
import com.nihilshell.launcher.ui.EndRow
import com.nihilshell.launcher.ui.LedGauge
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.bindIcon
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.isTablet
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.mono
import com.nihilshell.launcher.ui.ripple
import com.nihilshell.launcher.ui.rounded
import com.nihilshell.launcher.ui.rule
import com.nihilshell.launcher.ui.text
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * The card, the desktop's clock and the phone's: the time in dots, the date, the battery's LEDs, the next
 * alarm and the apps with unread notifications. Its box keeps the row of the unread ones even when there
 * are none, so the page doesn't move each time one comes.
 */
class ClockWidget(context: Context, name: String, private val host: Host) : Widget(context, name) {
    private val fonts = Nihil.fonts(context)
    val card = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
    }
    private val clock = context.text("", CLOCK_PHONE, Nihil.INK, fonts.dot).apply {
        gravity = Gravity.CENTER
        maxLines = 1
    }
    private val date = context.text("", Nihil.Text.LARGE, Nihil.DIM)
    private val gauge = LedGauge(context)
    private val battery = context.mono(color = Nihil.DIM)
    private val alarm = context.mono(color = Nihil.DIM)
    private val unread = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val unreadMore = context.mono(color = Nihil.DIM)
    private val fit = Paint()

    override val view: FrameLayout = object : FrameLayout(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val width = MeasureSpec.getSize(widthMeasureSpec)
            val most = minOf(width, context.dp(Home.CARD_MOST.toInt()))
            fitClock(if (context.isTablet) CLOCK_TABLET else CLOCK_PHONE, most - card.paddingLeft - card.paddingRight)
            card.measure(MeasureSpec.makeMeasureSpec(most, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            val tall = card.measuredHeight + if (unread.visibility == View.GONE) context.dp(UNREAD_ROW) else 0
            val height = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) MeasureSpec.getSize(heightMeasureSpec) else tall
            setMeasuredDimension(width, height)
        }

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            val left = (r - l - card.measuredWidth) / 2
            card.layout(left, 0, left + card.measuredWidth, card.measuredHeight)
        }
    }

    init {
        view.clipChildren = false
        view.clipToPadding = false
        card.background = rounded(Nihil.VOID, context.dp(Nihil.Radius.DRAWER), context.dp(1), Nihil.LINE)
        card.setPadding(context.dp(20), context.dp(18), context.dp(20), context.dp(16))
        card.addView(clock, llp(MATCH, WRAP))
        card.addView(date, llp(WRAP, WRAP).apply { topMargin = context.dp(6) })
        card.addView(context.rule(), llp(MATCH, context.dp(1)).apply {
            topMargin = context.dp(16)
            bottomMargin = context.dp(12)
        })
        // The alarm at the end of the battery's line, or under it when the card is too narrow for both.
        val status = EndRow(context).apply {
            addView(gauge)
            addView(battery)
            addView(alarm)
        }
        card.addView(status, llp(MATCH, WRAP))
        unread.addView(unreadMore)
        unread.setOnClickListener { host.openShade() }
        unread.background = ripple(context.dp(Nihil.Radius.CONTROL))
        unread.minimumHeight = context.dp(Nihil.TOUCH)
        unread.setPadding(0, 0, context.dp(6), 0)
        unread.visibility = View.GONE
        // 48 to the touch, its icons where they were drawn: into the card's padding below.
        card.addView(unread, llp(MATCH, WRAP).apply { bottomMargin = -context.dp(14) })
        view.addView(card, FrameLayout.LayoutParams(MATCH, WRAP))
        updateClock(animate = false)
    }

    override fun tall(width: Int): Int {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        return view.measuredHeight
    }

    override val node: View get() = card

    override fun outline(out: Rect) = out.set(card.left, card.top, card.right, card.bottom)

    override fun solidAt(x: Float, y: Float): Boolean =
        x >= card.left && x < card.right && y >= card.top && y < card.bottom

    override fun arranging(on: Boolean) {
        unread.isEnabled = !on
    }

    private var timeFormat: SimpleDateFormat? = null
    private var dateFormat: SimpleDateFormat? = null
    private var dateLocale: Locale? = null

    fun updateClock(animate: Boolean) {
        val now = Date()
        val is24 = DateFormat.is24HourFormat(context)
        val pattern = if (is24) "HH:mm" else "h:mm"
        // Made again only when the pattern or the language changes; the time zone set each minute.
        val times = timeFormat?.takeIf { it.toPattern() == pattern } ?: SimpleDateFormat(pattern, Locale.ROOT).also { timeFormat = it }
        times.timeZone = TimeZone.getDefault()
        val time = times.format(now)
        if (clock.text.toString() != time) {
            clock.text = time
            if (animate) {
                clock.alpha = 0.4f
                clock.animate().alpha(1f).setDuration(Nihil.NORMAL).setInterpolator(EASE).start()
            }
        }
        val locale = Locale.getDefault()
        val dates = dateFormat?.takeIf { dateLocale == locale }
            ?: SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale).also {
                dateFormat = it
                dateLocale = locale
            }
        dates.timeZone = TimeZone.getDefault()
        val day = dates.format(now).replaceFirstChar { it.titlecase(locale) }
        if (date.text.toString() != day) date.text = day
    }

    fun updateBattery(level: Int, charging: Boolean) {
        gauge.set(level, charging)
        val percent = context.getString(R.string.battery_percent, level)
        battery.text = if (charging) "$percent, ${context.getString(R.string.battery_charging)}" else percent
        battery.setTextColor(if (gauge.low) Nihil.INK else Nihil.DIM)
    }

    fun updateAlarm(text: String?) {
        alarm.visibility = if (text == null) View.GONE else View.VISIBLE
        alarm.text = text.orEmpty()
    }

    fun updateUnread(packages: List<String>, style: IconStyle) {
        while (unread.childCount > 1) unread.removeViewAt(0)
        val apps = packages.mapNotNull { Apps.byPackage(it) }.distinctBy { it.packageName }
        val size = context.dp(18)
        apps.take(MAX_UNREAD).forEachIndexed { index, entry ->
            val icon = ImageView(context)
            icon.bindIcon(entry, size, if (style == IconStyle.COLOR) IconStyle.COLOR else IconStyle.MONO)
            unread.addView(icon, index, llp(size, size).apply { marginEnd = context.dp(10) })
        }
        val extra = apps.size - MAX_UNREAD
        unreadMore.text = if (extra > 0) "+$extra" else ""
        unreadMore.visibility = if (extra > 0) View.VISIBLE else View.GONE
        unread.visibility = if (apps.isEmpty()) View.GONE else View.VISIBLE
        unread.contentDescription = apps.joinToString { it.label }
    }

    /** The clock at [sp], or smaller when large text would take it past the card's [room]. */
    private fun fitClock(sp: Float, room: Int) {
        val wanted = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, context.resources.displayMetrics)
        fit.set(clock.paint)
        fit.textSize = wanted
        val widest = fit.measureText("00:00")
        val size = Fit.shrink(wanted, widest, room.toFloat())
        if (clock.textSize != size) clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
    }

    private companion object {
        const val MAX_UNREAD = 6
        const val CLOCK_PHONE = 68f
        const val CLOCK_TABLET = 84f
        // What the row of unread apps adds to the card: 48 to the touch, 14 of it in the card's padding.
        const val UNREAD_ROW = Nihil.TOUCH - 14
    }
}
