package com.nihilshell.launcher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import android.widget.FrameLayout
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.Entry
import com.nihilshell.launcher.core.Home
import com.nihilshell.launcher.core.IconStyle
import com.nihilshell.launcher.home.AppsWidget
import com.nihilshell.launcher.home.ClockWidget
import com.nihilshell.launcher.home.HomePage
import com.nihilshell.launcher.home.Kinds
import com.nihilshell.launcher.home.Widget

/**
 * The home screen: its pages side by side, as the deck's, each laid out by the grid; their dots under
 * them on a piece of the frame when there are two or more; and, for TalkBack, All apps at the foot.
 */
class HomeView(context: Context, private val host: Host) : FrameLayout(context), HomePage.Pages {
    interface Host : Widget.Host {
        fun settle(names: Collection<String>, placed: Home.State)
    }

    private val pager = Workspaces(context)
    private val pages = ArrayList<HomePage.Scroll>()
    private val bar = DotsBar(context) { show(it) }
    private val made = LinkedHashMap<String, Widget>()
    private val opener = View(context).apply {
        contentDescription = context.getString(R.string.drawer_open)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }
    private val scrim = Paint().apply { color = Nihil.SCRIM }
    private var dim = false
    private var started = false
    private var shownPage = -1

    override var state: Home.State = Home.State()
        private set
    override val edges = IntArray(4)
    override val shaded: Boolean get() = !dim && !arranging
    override var arranging = false
        private set
    override var lifted: String? = null
        set(value) {
            if (field == value) return
            field?.let { made[it]?.view?.visibility = View.VISIBLE }
            field = value
            value?.let { made[it]?.view?.visibility = View.INVISIBLE }
            for (p in pages) p.page.invalidate()
        }
    override var chosen: String? = null
        set(value) {
            field = value
            for (p in pages) p.page.invalidate()
        }

    /** While arranging, what TalkBack can do with each one; outside, Arrange takes it there. */
    var editActions: ((Widget) -> AccessibilityDelegate)? = null
    var onArrange: (() -> Unit)? = null
    private var extra = false

    private var entries: (String) -> Entry? = { null }
    private var icons = true
    private var style = IconStyle.MONO
    private var reachActions: List<Pair<Int, () -> Unit>> = emptyList()
    private var time = false
    private var battery: Pair<Int, Boolean>? = null
    private var alarm: String? = null
    private var unread: Pair<List<String>, IconStyle> = emptyList<String>() to IconStyle.MONO

    init {
        setWillNotDraw(false)
        clipChildren = false
        addView(pager, lp(MATCH, MATCH))
        addView(bar, lp(WRAP, context.dp(Nihil.TOUCH), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        addView(opener, lp(MATCH, 0, Gravity.BOTTOM))
        pager.onPage = { page -> paged(page) }
    }

    val page: Int get() = pager.page

    val count: Int get() = pages.size

    fun show(index: Int, animate: Boolean = moving) = pager.show(index, animate)

    /** The page [index], laid out, if it is there. */
    fun pageAt(index: Int): HomePage? = pages.getOrNull(index)?.page

    val current: HomePage? get() = pageAt(pager.page)

    /** The pages slid by the finger while arranging, where the pager can't see it. */
    val slider: Workspaces get() = pager

    /** The page [index] scrolled by the finger while arranging. */
    fun scrollOf(index: Int): HomePage.Scroll? = pages.getOrNull(index)

    override fun widget(name: String): Widget? {
        made[name]?.let { return it }
        return Kinds.make(context, name, host)?.also { w ->
            made[name] = w
            when (w) {
                is ClockWidget -> clocked(w)
                is AppsWidget -> w.set(Home.keys(state, name).mapNotNull(entries), icons, style)
            }
            w.bind(state.opts[name].orEmpty())
            w.arranging(arranging)
            decorate(w)
        }
    }

    // What TalkBack can do with it: arrange the home, or, arranging, move it, size it and take it away.
    private fun decorate(w: Widget) {
        val edit = editActions
        w.node.accessibilityDelegate = when {
            arranging && edit != null -> edit(w)
            w is ClockWidget -> Reach(null, reachActions)
            else -> Reach(null, listOf(R.string.home_arrange to { onArrange?.invoke() ?: Unit }))
        }
    }

    private var keysRoom = 0

    /**
     * While arranging, the + and the ✓ take [room] pixels over the bottom: the pages end above them, with a gap,
     * and what was under them scrolls into sight, so nothing is drawn across a key.
     */
    fun keysRoom(room: Int) {
        keysRoom = room
        for (p in pages) room(p)
    }

    private fun room(scroll: HomePage.Scroll) {
        val bottom = if (arranging) keysRoom else 0
        if (scroll.paddingBottom != bottom) scroll.setPadding(0, 0, 0, bottom)
        scroll.isVerticalFadingEdgeEnabled = arranging
        scroll.setFadingEdgeLength(context.dp(24))
    }

    /** Arranging begins or ends: the scrim over the wallpaper, the borders, each widget still under the finger. */
    fun arranging(on: Boolean) {
        if (arranging == on) return
        arranging = on
        for (p in pages) room(p)
        if (!on) {
            lifted = null
            chosen = null
        }
        for (w in made.values) {
            w.arranging(on)
            decorate(w)
        }
        invalidate()
        for (p in pages) p.page.invalidate()
    }

    /** While arranging, the dots stand in the middle of the row of keys, [fromFoot] pixels over the bottom. */
    fun dotsAt(fromFoot: Int?) {
        val lp = bar.layoutParams as LayoutParams
        lp.bottomMargin = (fromFoot ?: (edges[3] + context.dp(FOOT / 2))) - context.dp(Nihil.TOUCH) / 2
        bar.layoutParams = lp
    }

    /** The dots give way to the cross while something is in the finger. */
    fun dotsShown(on: Boolean) {
        bar.alpha = if (on) 1f else 0f
        bar.isEnabled = on
    }

    /** The page whose dot is at the raw point, if the dots are there. */
    fun dotAt(rawX: Float, rawY: Float): Int? {
        if (!bar.isShown || bar.alpha == 0f) return null
        val row = bar.getChildAt(0) as? android.view.ViewGroup ?: return null
        for (i in 0 until row.childCount) if (local(row.getChildAt(i), rawX, rawY) != null) return i
        return null
    }

    /** The widget on the page in sight a long press at the raw point lifts, if any. */
    fun liftAt(rawX: Float, rawY: Float): String? {
        val scroll = pages.getOrNull(pager.page) ?: return null
        for (w in scroll.page.widgets) {
            val at = local(w.view, rawX, rawY) ?: continue
            if (w.holds(at[0], at[1])) return w.name
        }
        return null
    }

    override fun settle(names: Collection<String>, placed: Home.State) = host.settle(names, placed)

    /** What the home holds now, with how to find each key's app or site, and how its lists draw them. */
    fun setHome(state: Home.State, entries: (String) -> Entry?, icons: Boolean, style: IconStyle, extra: Boolean = false) {
        this.state = state
        this.extra = extra
        this.entries = entries
        this.icons = icons
        this.style = style
        // Gone from the home: its widget goes, and is made again if it comes back.
        for (name in made.keys.toList()) {
            if (name !in state.on) {
                made.remove(name)?.let {
                    it.onHidden()
                    it.view.visibility = View.VISIBLE
                }
            }
        }
        for (name in state.on) widget(name)
        for ((name, w) in made) {
            if (w is AppsWidget) w.set(Home.keys(state, name).mapNotNull(entries), icons, style)
            w.bind(state.opts[name].orEmpty())
        }
        val shown = state.copy(on = state.on.filter { made.containsKey(it) })
        // While arranging, a page past the last, made when something waits at the edge to go there.
        val n = Home.pages(shown) + if (extra) 1 else 0
        while (pages.size < n) {
            val page = HomePage.Scroll(context, HomePage(context, this))
            pages += page
            room(page)
            pager.addView(page)
        }
        while (pages.size > n) pager.removeView(pages.removeAt(pages.size - 1))
        pages.forEachIndexed { i, scroll ->
            scroll.page.index = i
            scroll.page.show(shown.on.filter { (shown.page[it] ?: 0) == i }.mapNotNull { made[it] })
            scroll.accessibilityPaneTitle = if (n > 1) context.getString(R.string.home_page, i + 1, n) else null
        }
        bar.pages(n, pager.page.coerceAtMost(n - 1), extra)
        if (pager.page > n - 1) pager.show(n - 1, animate = false)
        paged(pager.page)
        pager.requestLayout()
    }

    /** The home is in front, or no longer: the widgets of the page in sight work only while it is. */
    fun started(on: Boolean) {
        started = on
        shownPage = -1
        paged(pager.page)
    }

    private fun paged(page: Int) {
        bar.select(page)
        val now = if (started) page else -1
        if (now == shownPage) return
        pages.getOrNull(shownPage)?.page?.widgets?.forEach { it.onHidden() }
        shownPage = now
        pages.getOrNull(now)?.page?.widgets?.forEach { it.onShown() }
    }

    fun setCard(left: Int, top: Int, right: Int, bottom: Int) {
        edges[0] = left
        edges[1] = top
        edges[2] = right
        edges[3] = bottom
        // The dots in the middle of the band under the grid, where nothing of the page is.
        (bar.layoutParams as LayoutParams).bottomMargin = bottom + context.dp(FOOT / 2) - context.dp(Nihil.TOUCH) / 2
        opener.layoutParams.height = bottom + context.dp(FOOT)
        for (p in pages) p.page.requestLayout()
        requestLayout()
        invalidate()
    }

    /**
     * Without a swipe: All apps at the bottom, for TalkBack and Switch Access, and on it and on the
     * clock's card, the actions that the swipe and the long press reach. Each label's id is its action's.
     */
    fun reach(openDrawer: () -> Unit, actions: List<Pair<Int, () -> Unit>>) {
        reachActions = actions
        opener.accessibilityDelegate = Reach(openDrawer, actions)
        for (w in made.values) decorate(w)
    }

    private fun clocked(w: ClockWidget) {
        w.card.isScreenReaderFocusable = true
        decorate(w)
        if (time) w.updateClock(animate = false)
        battery?.let { (level, charging) -> w.updateBattery(level, charging) }
        w.updateAlarm(alarm)
        w.updateUnread(unread.first, unread.second)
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
        for (p in pages) p.page.invalidate()
    }

    private val clocks: List<ClockWidget> get() = made.values.filterIsInstance<ClockWidget>()

    fun updateClock(animate: Boolean) {
        time = true
        clocks.forEach { it.updateClock(animate) }
    }

    fun updateBattery(level: Int, charging: Boolean) {
        battery = level to charging
        clocks.forEach { it.updateBattery(level, charging) }
    }

    fun updateAlarm(text: String?) {
        alarm = text
        clocks.forEach { it.updateAlarm(text) }
    }

    fun updateUnread(packages: List<String>, style: IconStyle) {
        unread = packages to style
        clocks.forEach { it.updateUnread(packages, style) }
    }

    /** Whether what's under the finger scrolls that way first: a list, or a page taller than the window. */
    fun scrollableAt(rawX: Float, rawY: Float, dy: Float): Boolean {
        val scroll = pages.getOrNull(pager.page) ?: return false
        for (w in scroll.page.widgets) {
            val at = local(w.view, rawX, rawY) ?: continue
            if (w.scrollsAt(at[0], at[1], dy)) return true
        }
        return local(scroll, rawX, rawY) != null && scroll.canScrollVertically(if (dy < 0) 1 else -1)
    }

    /** Whether the finger is on the home's background: not on a card, a row or the dots. */
    fun backgroundAt(rawX: Float, rawY: Float): Boolean {
        if (bar.isShown && local(bar, rawX, rawY) != null) return false
        val scroll = pages.getOrNull(pager.page) ?: return true
        for (w in scroll.page.widgets) {
            val at = local(w.view, rawX, rawY) ?: continue
            if (w.solidAt(at[0], at[1])) return false
        }
        return true
    }

    private val spot = IntArray(2)

    /** (rawX, rawY) in [view]'s own pixels, or null if it isn't over it. */
    private fun local(view: View, rawX: Float, rawY: Float): FloatArray? {
        if (!view.isShown) return null
        view.getLocationOnScreen(spot)
        val x = rawX - spot[0]
        val y = rawY - spot[1]
        return if (x >= 0 && x < view.width && y >= 0 && y < view.height) floatArrayOf(x, y) else null
    }

    override fun onDraw(canvas: Canvas) {
        if (dim || arranging) canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrim)
    }

    /** The pages' dots on a capsule of the frame's black, so they show over any wallpaper. */
    private class DotsBar(context: Context, private val pick: (Int) -> Unit) : FrameLayout(context) {
        private var dots: PageDots? = null
        private var n = 0
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Nihil.VOID }

        init {
            setWillNotDraw(false)
            visibility = View.GONE
        }

        fun pages(count: Int, current: Int, extra: Boolean) {
            if (count != n) {
                n = count
                dots?.let { removeView(it) }
                dots = if (count < 2) null else PageDots(
                    context,
                    List(count) { context.getString(R.string.home_page, it + 1, count) },
                    vertical = false,
                ) { pick(it) }.also { addView(it, lp(WRAP, MATCH)) }
            }
            dots?.hollow(extra)
            visibility = if (count < 2) View.GONE else View.VISIBLE
            select(current)
        }

        fun select(index: Int) {
            dots?.select(index)
        }

        override fun onDraw(canvas: Canvas) {
            val row = dots ?: return
            if (row.childCount == 0) return
            val first = row.getChildAt(0)
            val last = row.getChildAt(row.childCount - 1)
            val half = context.dp(CAPSULE / 2f)
            val y = height / 2f
            val left = row.left + (first.left + first.right) / 2f - context.dp(18f)
            val right = row.left + (last.left + last.right) / 2f + context.dp(18f)
            canvas.drawRoundRect(left, y - half, right, y + half, half, half, paint)
        }
    }

    private companion object {
        const val FOOT = 22
        const val CAPSULE = 18
    }
}
