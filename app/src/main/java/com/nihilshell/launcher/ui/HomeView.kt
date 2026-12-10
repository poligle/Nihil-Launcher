package com.nihilshell.launcher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Shader
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.os.Bundle
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import android.widget.ScrollView
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.Entry
import com.nihilshell.launcher.core.Apps
import com.nihilshell.launcher.core.Fit
import com.nihilshell.launcher.core.IconStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class HomeView(context: Context, private val host: Host) : FrameLayout(context) {
    interface Host {
        fun launch(entry: Entry, from: View)
        fun menu(entry: Entry, from: View)
        fun openShade()
        fun orderFavorites(keys: List<String>)
        fun closeMenu()
    }

    private val fonts = Nihil.fonts(context)
    private val header = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val card = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
    }
    private val clock = context.text("", 68f, Nihil.INK, fonts.dot).apply {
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
    private val favorites = ReorderGrid(context, 1, context.dp(52))
    private val favoritesHolder = FrameLayout(context)
    private val favoritesScroll = object : ScrollView(context) {
        override fun getBottomFadingEdgeStrength(): Float = 0f
    }.apply {
        isVerticalScrollBarEnabled = false
        isFillViewport = true
        overScrollMode = View.OVER_SCROLL_NEVER
        isVerticalFadingEdgeEnabled = true
        setFadingEdgeLength(context.dp(56))
        outlineProvider = ViewOutlineProvider.BOUNDS
        clipToOutline = true
    }
    private var shownKeys: List<String> = emptyList()
    private val empty = context.mono(context.getString(R.string.favorites_empty), color = Nihil.INK)
    private val opener = View(context).apply {
        contentDescription = context.getString(R.string.drawer_open)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    private val scrim = Paint()
    private val fit = Paint()
    private var bottomShade: Shader? = null
    private var shadeFor = ""
    private var shadeLeft = 0
    private var dim = false
    private var bandTop = 0
    private var insetLeft = 0
    private var insetTop = 0
    private var insetRight = 0

    init {
        setWillNotDraw(false)
        clipChildren = false
        header.clipChildren = false
        header.clipToPadding = false

        card.background = rounded(Nihil.VOID, context.dp(Nihil.Radius.DRAWER), context.dp(1), Nihil.LINE)
        card.setPadding(context.dp(20), context.dp(18), context.dp(20), context.dp(16))
        card.addView(clock, llp(MATCH, WRAP))
        card.addView(date, llp(WRAP, WRAP).apply { topMargin = context.dp(6) })
        card.addView(context.rule(), llp(MATCH, context.dp(1)).apply {
            topMargin = context.dp(16)
            bottomMargin = context.dp(12)
        })

        val status = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(gauge, llp(WRAP, WRAP))
            addView(battery, llp(0, WRAP, 1f).apply { marginStart = context.dp(10) })
            addView(alarm, llp(WRAP, WRAP).apply { marginStart = context.dp(10) })
        }
        card.addView(status, llp(MATCH, WRAP))

        unread.addView(unreadMore)
        unread.setOnClickListener { host.openShade() }
        unread.background = ripple(context.dp(Nihil.Radius.CONTROL))
        unread.minimumHeight = context.dp(Nihil.TOUCH)
        unread.setPadding(0, 0, context.dp(6), 0)
        // 48 to the touch, its icons where they were drawn: into the card's padding below.
        card.addView(unread, llp(MATCH, WRAP).apply { bottomMargin = -context.dp(14) })

        header.addView(card, llp(MATCH, WRAP))
        addView(header, lp(MATCH, WRAP, Gravity.TOP))
        favoritesHolder.addView(favorites, lp(MATCH, WRAP, Gravity.BOTTOM))
        favoritesScroll.addView(favoritesHolder, ViewGroup.LayoutParams(MATCH, WRAP))
        addView(favoritesScroll, lp(MATCH, MATCH))
        favorites.onReorder = { from, to ->
            val keys = shownKeys.toMutableList()
            keys.add(to, keys.removeAt(from))
            shownKeys = keys
            host.orderFavorites(keys)
        }
        addView(empty, lp(MATCH, WRAP, Gravity.BOTTOM))
        addView(opener, lp(MATCH, 0, Gravity.BOTTOM))

        // The shade follows the first favourite: no shadow on the text, the scrim behind it.
        val moved = OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> invalidate() }
        for (view in listOf(favoritesScroll, favorites, empty)) view.addOnLayoutChangeListener(moved)
        favoritesScroll.setOnScrollChangeListener { _, _, _, _, _ -> invalidate() }
        updateClock(animate = false)
    }

    fun setCard(left: Int, top: Int, right: Int, bottom: Int) {
        insetLeft = left
        insetTop = top
        insetRight = right
        bandTop = top
        val side = context.dp(24)
        favoritesHolder.setPadding(side - context.dp(8), 0, side, bottom + context.dp(22))
        empty.setPadding(side, 0, side, bottom + context.dp(34))
        opener.layoutParams.height = bottom + context.dp(22)
        requestLayout()
        invalidate()
    }

    /**
     * Without a swipe: All apps at the bottom, for TalkBack and Switch Access, and on it and on the
     * clock's card, the actions that the swipe and the long press reach. Each label's id is its action's.
     */
    fun reach(openDrawer: () -> Unit, actions: List<Pair<Int, () -> Unit>>) {
        card.isScreenReaderFocusable = true
        card.accessibilityDelegate = Reach(null, actions)
        opener.accessibilityDelegate = Reach(openDrawer, actions)
    }

    private class Reach(private val click: (() -> Unit)?, private val actions: List<Pair<Int, () -> Unit>>) : AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            if (click != null) {
                info.className = android.widget.Button::class.java.name
                info.isClickable = true
                info.addAction(AccessibilityAction.ACTION_CLICK)
            }
            for ((label, _) in actions) info.addAction(AccessibilityAction(label, host.context.getString(label)))
        }

        override fun performAccessibilityAction(host: View, action: Int, args: Bundle?): Boolean {
            if (action == AccessibilityNodeInfo.ACTION_CLICK && click != null) {
                click.invoke()
                return true
            }
            actions.firstOrNull { it.first == action }?.let {
                it.second()
                return true
            }
            return super.performAccessibilityAction(host, action, args)
        }
    }

    fun setDim(value: Boolean) {
        dim = value
        invalidate()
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

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val wide = w > MeasureSpec.getSize(heightMeasureSpec)
        val pane = minOf((w - insetLeft - insetRight - context.dp(GAP)) / 2, context.dp(PANE_MAX))
        val cardWidth = if (wide) insetLeft + pane else minOf(w, context.dp(CARD_MAX))
        val tablet = context.isTablet
        header.setPadding(
            insetLeft + context.dp(14),
            insetTop + context.dp(14),
            (if (wide) 0 else insetRight) + context.dp(14),
            0,
        )
        fitClock(if (tablet) CLOCK_TABLET else CLOCK_PHONE, cardWidth - header.paddingLeft - header.paddingRight - card.paddingLeft - card.paddingRight)
        (header.layoutParams as? LayoutParams)?.apply {
            width = cardWidth
            gravity = if (wide) Gravity.TOP or Gravity.START else Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }
        header.measure(MeasureSpec.makeMeasureSpec(cardWidth, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        (favoritesScroll.layoutParams as? LayoutParams)?.apply {
            width = if (wide) pane else LayoutParams.MATCH_PARENT
            gravity = if (wide) Gravity.TOP or Gravity.END else Gravity.TOP or Gravity.START
            topMargin = if (wide) 0 else header.measuredHeight + context.dp(10)
            leftMargin = if (wide) 0 else insetLeft
            rightMargin = insetRight
        }
        (empty.layoutParams as? LayoutParams)?.apply {
            width = if (wide) pane else LayoutParams.MATCH_PARENT
            gravity = if (wide) Gravity.BOTTOM or Gravity.END else Gravity.BOTTOM
            leftMargin = if (wide) 0 else insetLeft
            rightMargin = insetRight
        }
        shadeLeft = if (wide) w - insetRight - pane else 0
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    /** The clock at [sp], or smaller when large text would take it past the card's [room]. */
    private fun fitClock(sp: Float, room: Int) {
        val wanted = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics)
        fit.set(clock.paint)
        fit.textSize = wanted
        val widest = fit.measureText("00:00")
        val size = Fit.shrink(wanted, widest, room.toFloat())
        if (clock.textSize != size) clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
    }

    fun favoritesScrollAt(rawX: Float, rawY: Float, dy: Float): Boolean {
        val at = IntArray(2)
        favoritesScroll.getLocationOnScreen(at)
        val inside = rawX >= at[0] && rawX < at[0] + favoritesScroll.width && rawY >= at[1] && rawY < at[1] + favoritesScroll.height
        return inside && favoritesScroll.canScrollVertically(if (dy < 0) 1 else -1)
    }

    fun backgroundAt(x: Float, y: Float): Boolean {
        if (contains(header, x, y)) return false
        for (i in 0 until favorites.childCount) if (contains(favorites.getChildAt(i), x, y)) return false
        return true
    }

    private fun contains(view: View, x: Float, y: Float): Boolean {
        if (!view.isShown) return false
        val at = IntArray(2)
        view.getLocationOnScreen(at)
        return x >= at[0] && x < at[0] + view.width && y >= at[1] && y < at[1] + view.height
    }

    fun setFavorites(entries: List<Entry>, icons: Boolean, style: IconStyle) {
        favorites.removeAllViews()
        shownKeys = entries.map { it.key }
        empty.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
        val size = context.dp(24)
        for (entry in entries) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(context.dp(8), 0, context.dp(14), 0)
                background = ripple(context.dp(Nihil.Radius.ROW))
                contentDescription = entry.label
                setOnClickListener { host.launch(entry, this) }
                setOnLongClickListener {
                    host.menu(entry, this)
                    favorites.arm(this) { host.closeMenu() }
                    true
                }
            }
            favorites.movable(row)
            if (icons) {
                val icon = ImageView(context)
                icon.bindIcon(entry, size, style)
                row.addView(icon, llp(size, size).apply { marginEnd = context.dp(16) })
            }
            val label = context.text(entry.label, Nihil.Text.HEADING, Nihil.INK, fonts.sans, -0.01f).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            row.addView(label, llp(WRAP, WRAP))
            favorites.addView(row)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (dim) {
            canvas.drawColor(Nihil.SCRIM)
            return
        }
        val full = shadeFrom()
        val bottomStart = full - context.dp(FADE)
        val fadeFrom = if (shadeLeft > 0) shadeLeft - context.dp(FADE) else 0f
        val key = "$w $h $full $shadeLeft"
        if (key != shadeFor) {
            shadeFor = key
            val rising = LinearGradient(0f, bottomStart, 0f, full, 0, Nihil.SCRIM, Shader.TileMode.CLAMP)
            bottomShade = if (shadeLeft <= 0) rising else ComposeShader(
                rising,
                LinearGradient(fadeFrom, 0f, shadeLeft + context.dp(8f), 0f, 0, 0xFF000000.toInt(), Shader.TileMode.CLAMP),
                PorterDuff.Mode.DST_IN,
            )
        }
        scrim.shader = bottomShade
        canvas.drawRect(fadeFrom.coerceAtLeast(0f), bottomStart, w, h, scrim)
    }

    /** Where the first favourite in sight begins, or the line said when there are none: the scrim is full from there down. */
    private fun shadeFrom(): Float {
        if (favorites.childCount == 0) return empty.top.toFloat()
        val first = (0 until favorites.childCount).minOf { favorites.getChildAt(it).top }
        val top = favoritesScroll.top + favoritesHolder.top + favorites.top + first - favoritesScroll.scrollY
        return maxOf(top, favoritesScroll.top).toFloat()
    }

    private companion object {
        const val MAX_UNREAD = 6
        const val CARD_MAX = 560
        const val PANE_MAX = 440
        const val GAP = 16
        const val CLOCK_PHONE = 68f
        const val CLOCK_TABLET = 84f
        const val FADE = 56f
    }
}
