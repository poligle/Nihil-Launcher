package com.nihilshell.launcher.home

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import android.widget.FrameLayout
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.Home
import com.nihilshell.launcher.core.HomeGrid
import com.nihilshell.launcher.core.Keys
import com.nihilshell.launcher.ui.Arming
import com.nihilshell.launcher.ui.EASE
import com.nihilshell.launcher.ui.HomeView
import com.nihilshell.launcher.ui.LineIcon
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.RoundKey
import com.nihilshell.launcher.ui.againTo
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.moving
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Arranging the home, as the desktop's widgets are arranged ([Home.Arranging]): nothing is kept until it
 * ends. A layer over the pages and the frame that takes every touch while it lasts: what's held goes with
 * the finger, its corner sizes it, the cross takes it away, a side held goes to the page beside; + adds,
 * ✓ or a tap on a gap keeps all of it, back puts back what was.
 */
class Arrange(context: Context, private val home: HomeView, private val host: Host) : FrameLayout(context) {
    interface Host {
        /** What the home holds, as kept. */
        val kept: Home.State

        fun keep(state: Home.State)

        /** Files of the home to take away, and those put in meanwhile to move into place. */
        fun files(remove: List<String>, move: List<String>)

        /** Android's widget ids no longer wanted. */
        fun release(ids: List<Int>)

        /** The home drawn again from what it holds now. */
        fun refresh()

        /** No drawer, shade or menu while arranging. */
        fun hold(on: Boolean)

        /** The catalog of what can be added. */
        fun catalog()

        fun notice(text: CharSequence, hold: Long)
    }

    private var arranging: Home.Arranging? = null

    val active: Boolean get() = arranging != null

    /** What the home holds while arranged, shown in place of what's kept. */
    val now: Home.State? get() = arranging?.now

    /** A page past the last, made while something waits at the side to go there. */
    var extra = false
        private set

    private val density = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val plus = RoundKey(context, LineIcon.Shape.PLUS, DRAWN)
    private val done = RoundKey(context, LineIcon.Shape.CHECK, DRAWN)
    private val cross = RoundKey(context, LineIcon.Shape.CLOSE, 56)
    private val arming = Arming(done) { armed -> paintDone(armed) }
    private val spot = IntArray(2)
    private val here = IntArray(2)
    private val rect = Rect()

    /** How far over the bottom the row of keys stands, its middle: the notice goes over it. */
    var row = 0
        private set

    init {
        visibility = View.GONE
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setWillNotDraw(false)
        plus.contentDescription = context.getString(R.string.home_add_widget)
        plus.setOnClickListener { host.catalog() }
        done.setOnClickListener { apply() }
        paintDone(false)
        cross.contentDescription = context.getString(R.string.home_remove)
        cross.isFocusable = false
        cross.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        // From the keyboard: what's ringed goes, as if let go on it.
        cross.setOnClickListener { home.chosen?.let { act(it, Op.REMOVE) } }
        cross.visibility = View.INVISIBLE
        paintCross(hot = false, doom = false)
        for (key in listOf(plus, done, cross)) addView(key, LayoutParams(0, 0))
        home.editActions = { w -> Actions(w) }
        home.onArrange = { begin() }
    }

    /**
     * The frame's edges and the bottom the system keeps for its gestures: the + and ✓ and the cross stand over
     * that, never on it, and the dots with them.
     */
    fun insets(left: Int, right: Int, bottom: Int, gestures: Int) {
        row = max(bottom + context.dp(FOOT / 2), gestures + context.dp(CROSS / 2))
        val touch = context.dp(Nihil.TOUCH)
        val side = context.dp(SIDE)
        place(plus, android.view.Gravity.LEFT, left + side - touch / 2, touch)
        place(done, android.view.Gravity.RIGHT, right + side - touch / 2, touch)
        place(cross, android.view.Gravity.CENTER_HORIZONTAL, 0, context.dp(CROSS))
        home.keysRoom(row + context.dp(DRAWN / 2 + CLEAR))
        if (active) home.dotsAt(row)
    }

    // A key [size] across, [margin] in from the side [gravity] says, its middle [row] over the bottom.
    private fun place(key: View, gravity: Int, margin: Int, size: Int) {
        val lp = key.layoutParams as LayoutParams
        lp.width = size
        lp.height = size
        lp.gravity = android.view.Gravity.BOTTOM or gravity
        lp.leftMargin = if (gravity == android.view.Gravity.LEFT) margin else 0
        lp.rightMargin = if (gravity == android.view.Gravity.RIGHT) margin else 0
        lp.bottomMargin = row - size / 2
        key.layoutParams = lp
    }

    // ---- Beginning and ending ----------------------------------------------------------------------

    /** Arranging begins, from a long press, Arrange in a menu or TalkBack. False if it had already. */
    fun begin(): Boolean {
        if (arranging != null) return false
        arranging = Home.Arranging(host.kept)
        extra = false
        visibility = View.VISIBLE
        host.hold(true)
        // What's shown is what's being arranged: nothing to draw again but the borders and the scrim.
        home.arranging(true)
        home.dotsAt(row)
        return true
    }

    /** The catalog, as from the + key. */
    fun catalog() {
        if (active) host.catalog()
    }

    /** ✓, a tap on a gap, Home: all of it kept; with something to lose, a second time within the time to act. */
    fun apply() {
        val a = arranging ?: return
        if (a.lost().isEmpty()) {
            end(a.keep(), keep = true)
        } else {
            arming.tap { arranging?.let { end(it.keep(), keep = true) } }
        }
    }

    /** Back or Esc: all as it was when arranging began. */
    fun discard() {
        val a = arranging ?: return
        end(a.undo(), keep = false)
    }

    /** The home left (the screen off, a call): what was done is kept, but what needed a second tap comes back. */
    fun stop() {
        val a = arranging ?: return
        a.spare()
        end(a.keep(), keep = true)
    }

    private fun end(outcome: Home.Outcome, keep: Boolean) {
        ring(null)
        drop()
        arranging = null
        extra = false
        arming.set(false)
        visibility = View.GONE
        home.arranging(false)
        home.dotsAt(null)
        home.dotsShown(true)
        host.hold(false)
        host.files(outcome.remove, outcome.move)
        host.release(outcome.release)
        if (keep) host.keep(outcome.state)
        host.refresh()
    }

    /** A widget's setting changed while arranging (a place, a photo): kept with the rest, or put back with it. */
    fun option(name: String, key: String, value: Any?) {
        val a = arranging ?: return
        a.option(name, key, value)
        host.refresh()
    }

    /** An Android widget's id bound while arranging: let go if the arranging is undone. */
    fun bound(id: Int) {
        arranging?.bind(id)
    }

    /** A photo put in while arranging, beside it as name.staged until it's kept. */
    fun picture(name: String) {
        val a = arranging ?: return
        a.picture(name)
        host.refresh()
    }

    /** What a page found for those with no place in its class, kept with the rest while arranging. */
    fun settle(names: Collection<String>, placed: Home.State) {
        val a = arranging ?: return
        val before = a.now
        a.settle(names, placed)
        if (a.now != before) host.refresh()
    }

    // ---- Touch -------------------------------------------------------------------------------------

    private sealed class Target {
        object Gap : Target()
        class Dot(val page: Int) : Target()
        class Corner(val name: String) : Target()
        class Body(val name: String) : Target()
        class Row(val list: AppsWidget, val index: Int) : Target()
    }

    /** One in the finger: its picture, where the finger holds it, and the box it had in grid units. */
    private class Held(
        val name: String,
        val picture: Bitmap?,
        val grabX: Float,
        val grabY: Float,
        val outline: Rect,
        val box: HomeGrid.Box,
        val page: Int,
    )

    /** An app in the finger: from [list], [index] in it, its row [w] × [h]. */
    private class App(val list: String, val key: String, val index: Int, val w: Int, val h: Int, val picture: Bitmap?, val grabX: Float, val grabY: Float, val page: Int)

    private class Sizing(val name: String, val page: Int, val from: HomeGrid.Box, val edge: HomeGrid.Edge, val x: Float, val y: Float, val others: List<HomeGrid.Box>) {
        var last: Home.Size? = null
    }

    private var target: Target? = null
    private var downX = 0f
    private var downY = 0f
    private var lastY = 0f
    private var held: Held? = null
    private var app: App? = null
    private var sizing: Sizing? = null
    private var paging = false
    private var scrolling = false
    private var tracker: VelocityTracker? = null
    private var fingerX = 0f
    private var fingerY = 0f
    private var hot = false
    private var doom = false
    private var binned = 0f
    private var binning: ValueAnimator? = null
    private var into: AppsWidget? = null
    private var intoAt: Int? = null
    private var outlined: HomeGrid.Box? = null
    private var side = 0
    private val flip = Runnable { flipPage() }

    /** A long press on [name]: arranging begins, with it in the finger from here. */
    fun lift(name: String, rawX: Float, rawY: Float) {
        val widget = home.current?.widgets?.firstOrNull { it.name == name } ?: return
        begin()
        getLocationOnScreen(here)
        take(widget, rawX - here[0], rawY - here[1])
    }

    /** A row held and moved: arranging begins with the app in the finger. */
    fun liftApp(list: AppsWidget, key: String, row: View, rawX: Float, rawY: Float): Boolean {
        val index = list.keys.indexOf(key)
        if (index < 0) return false
        begin()
        getLocationOnScreen(here)
        takeApp(list, index, rawX - here[0], rawY - here[1])
        return true
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (arranging == null) return false
        val x = ev.x
        val y = ev.y
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            tracker?.recycle()
            tracker = VelocityTracker.obtain()
        }
        tracker?.addMovement(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                ring(null)
                drop()
                target = hit(x, y)
                downX = x
                downY = y
                lastY = y
            }
            MotionEvent.ACTION_MOVE -> {
                val t = target
                if (t != null && held == null && app == null && sizing == null && !paging && !scrolling && hypot(x - downX, y - downY) > slop) {
                    start(t, x, y)
                }
                follow(x, y)
            }
            MotionEvent.ACTION_UP -> {
                val t = target
                when {
                    held != null -> dropHeld(x, y)
                    app != null -> dropApp()
                    sizing != null -> sizing = null
                    paging -> {
                        tracker?.computeCurrentVelocity(1000)
                        home.slider.endDrag(tracker?.xVelocity ?: 0f)
                    }
                    scrolling -> Unit
                    t is Target.Gap -> apply()
                    t is Target.Dot -> home.show(t.page)
                    t is Target.Body -> home.current?.widgets?.firstOrNull { it.name == t.name }?.options()
                }
                drop()
            }
            MotionEvent.ACTION_CANCEL -> {
                if (paging) home.slider.endDrag(0f)
                drop()
            }
        }
        return true
    }

    // What's under (x, y) of this layer, on the page in sight: a corner first, then a row, then a widget.
    private fun hit(x: Float, y: Float): Target {
        getLocationOnScreen(here)
        home.dotAt(x + here[0], y + here[1])?.let { return Target.Dot(it) }
        val page = home.current ?: return Target.Gap
        page.getLocationOnScreen(spot)
        val px = x + here[0] - spot[0]
        val py = y + here[1] - spot[1]
        val widgets = page.widgets.filter { it.view.visibility == View.VISIBLE && it.view.width > 0 }
        for (w in widgets.asReversed()) {
            page.corner(w, rect)
            if (rect.contains(px.toInt(), py.toInt())) return Target.Corner(w.name)
        }
        for (w in widgets.asReversed()) {
            val lx = px - w.view.left
            val ly = py - w.view.top
            w.outline(rect)
            if (!rect.contains(lx.toInt(), ly.toInt())) continue
            if (w is AppsWidget) {
                val i = w.rowAt(lx, ly)
                if (i >= 0) return Target.Row(w, i)
            }
            return Target.Body(w.name)
        }
        return Target.Gap
    }

    private fun start(t: Target, x: Float, y: Float) {
        when (t) {
            is Target.Corner -> {
                val page = home.current ?: return
                val laid = page.layout?.laid?.get(t.name) ?: return
                val others = page.layout?.laid.orEmpty().filterKeys { it != t.name }.values.map { it.box }
                sizing = Sizing(t.name, home.page, laid.box, page.edgeOf(t.name), x, y, others)
                home.chosen = t.name
            }
            is Target.Body -> {
                val widget = home.current?.widgets?.firstOrNull { it.name == t.name } ?: return
                take(widget, downX, downY)
            }
            is Target.Row -> takeApp(t.list, t.index, downX, downY)
            is Target.Gap, is Target.Dot -> {
                if (abs(x - downX) > abs(y - downY)) {
                    paging = true
                    home.slider.beginDrag()
                } else {
                    scrolling = true
                }
            }
        }
    }

    // Picked up: a picture of it in the finger, held where the finger is; the widget itself hidden meanwhile.
    private fun take(widget: Widget, x: Float, y: Float) {
        val page = home.current ?: return
        val laid = page.layout?.laid?.get(widget.name) ?: return
        widget.view.getLocationOnScreen(spot)
        getLocationOnScreen(here)
        val outline = Rect().also { widget.outline(it) }
        val picture = picture(widget.view, outline)
        held = Held(widget.name, picture, x - (spot[0] - here[0]), y - (spot[1] - here[1]), outline, laid.box, home.page)
        home.lifted = widget.name
        home.chosen = widget.name
        home.dotsShown(false)
        cross.visibility = View.VISIBLE
        fingerX = x
        fingerY = y
        widget.view.performHapticFeedback(com.nihilshell.launcher.ui.DRAG_START)
        invalidate()
    }

    private fun takeApp(list: AppsWidget, index: Int, x: Float, y: Float) {
        val row = list.row(index) ?: return
        val key = list.keys.getOrNull(index) ?: return
        row.getLocationOnScreen(spot)
        getLocationOnScreen(here)
        val outline = Rect(0, 0, row.width, row.height)
        val picture = picture(row, outline)
        app = App(list.name, key, index, row.width, row.height, picture, x - (spot[0] - here[0]), y - (spot[1] - here[1]), home.page)
        list.hide(index)
        home.dotsShown(false)
        cross.visibility = View.VISIBLE
        fingerX = x
        fingerY = y
        row.performHapticFeedback(com.nihilshell.launcher.ui.DRAG_START)
        invalidate()
    }

    // A picture of [view]'s [outline], no bigger than four million pixels: a list as tall as a tablet is drawn smaller and stretched.
    private fun picture(view: View, outline: Rect): Bitmap? {
        val w = outline.width()
        val h = outline.height()
        if (w <= 0 || h <= 0) return null
        val scale = minOf(1f, sqrt(MOST_PIXELS / (w.toFloat() * h)))
        val bitmap = runCatching { Bitmap.createBitmap((w * scale).roundToInt().coerceAtLeast(1), (h * scale).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888) }.getOrNull()
            ?: return null
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        canvas.translate(-outline.left.toFloat(), -outline.top.toFloat())
        runCatching { view.draw(canvas) }
        return bitmap
    }

    private fun follow(x: Float, y: Float) {
        fingerX = x
        fingerY = y
        val s = sizing
        val h = held
        when {
            h != null -> {
                bin(overCross(x, y), arranging?.loses(h.name) == true)
                sides(x)
                invalidate()
            }
            app != null -> {
                hoverApp(x, y)
                sides(x)
                invalidate()
            }
            s != null -> size(s, x, y)
            paging -> home.slider.dragTo(x - downX)
            scrolling -> {
                home.scrollOf(home.page)?.scrollBy(0, (lastY - y).roundToInt())
                lastY = y
            }
        }
    }

    private fun overCross(x: Float, y: Float): Boolean {
        if (cross.visibility != View.VISIBLE) return false
        val cx = cross.left + cross.width / 2f
        val cy = cross.top + cross.height / 2f
        return hypot(x - cx, y - cy) <= context.dp(CROSS / 2f) * (if (hot) 1.2f else 1f)
    }

    // Over the cross: it grows and turns ink, what's in the finger shrinks to a third towards it; red if it would lose something.
    private fun bin(on: Boolean, loses: Boolean) {
        val nowDoom = on && loses
        if (on == hot && nowDoom == doom) return
        hot = on
        doom = nowDoom
        paintCross(on, nowDoom)
        val scale = if (on) 1.2f else 1f
        if (moving) cross.animate().scaleX(scale).scaleY(scale).setDuration(Nihil.FAST).setInterpolator(EASE).start() else {
            cross.scaleX = scale
            cross.scaleY = scale
        }
        binning?.cancel()
        val to = if (on) 1f else 0f
        if (!moving) {
            binned = to
            invalidate()
            return
        }
        binning = ValueAnimator.ofFloat(binned, to).apply {
            duration = Nihil.FAST
            interpolator = EASE
            addUpdateListener {
                binned = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    // Held at a side, the page beside comes after half a second, and the next every 0.7 s while it stays.
    private fun sides(x: Float) {
        val edge = context.dp(EDGE)
        val now = when {
            x < edge -> -1
            x > width - edge -> 1
            else -> 0
        }
        if (now == side) return
        side = now
        removeCallbacks(flip)
        if (now != 0) postDelayed(flip, FIRST_FLIP)
    }

    private fun flipPage() {
        if (side == 0 || arranging == null) return
        val to = home.page + side
        if (to < 0) return
        if (to >= home.count) {
            if (extra) return
            extra = true
            host.refresh()
        }
        home.show(to)
        postDelayed(flip, NEXT_FLIP)
    }

    // An app over a list makes room in it; over a gap, the outline of the list it would make; over the cross, nothing.
    private fun hoverApp(x: Float, y: Float) {
        val a = app ?: return
        bin(overCross(x, y), false)
        if (hot) {
            makeRoom(null, null)
            outlined = null
            return
        }
        val page = home.current ?: return
        getLocationOnScreen(here)
        for (w in page.widgets) {
            if (w !is AppsWidget || w.view.visibility != View.VISIBLE) continue
            w.view.getLocationOnScreen(spot)
            val lx = x + here[0] - spot[0]
            val ly = y + here[1] - spot[1]
            if (lx < 0 || ly < 0 || lx >= w.view.width || ly >= w.view.height) continue
            val from = if (w.name == a.list && home.page == a.page) a.index else null
            makeRoom(w, w.slotAt(ly, from))
            outlined = null
            return
        }
        makeRoom(null, null)
        outlined = newList(page, x, y)
    }

    private fun makeRoom(list: AppsWidget?, at: Int?) {
        val a = app ?: return
        if (list === into && at == intoAt) return
        into?.let { if (it !== list) it.gap(if (it.name == a.list) a.index else null, null) }
        into = list
        intoAt = at
        list?.gap(if (list.name == a.list && home.page == a.page) a.index else null, at)
    }

    // A list for one app, at the finger: as wide as a list comes, or narrower where that doesn't fit; two rows tall.
    private fun newList(page: HomePage, x: Float, y: Float): HomeGrid.Box? {
        val d = page.desk ?: return null
        val (gx, gy) = grid(page, x, y) ?: return null
        val spec = Home.SPECS.getValue("apps")
        val others = page.layout?.laid.orEmpty().values.map { it.box }
        for (w in HomeGrid.span(spec.natural.w.toFloat(), d) downTo spec.least.w) {
            val col = (gx / d.pitch - w / 2f).roundToInt()
            val top = (gy - spec.least.h / 2f).roundToInt()
            HomeGrid.room(w, spec.least.h, col, top, others, d)?.let { return it }
        }
        return null
    }

    // (x, y) of this layer on [page]'s grid, in dp from its top left.
    private fun grid(page: HomePage, x: Float, y: Float): Pair<Float, Float>? {
        if (page.desk == null) return null
        getLocationOnScreen(here)
        page.getLocationOnScreen(spot)
        val gx = (x + here[0] - spot[0] - page.grid[0]) / density
        val gy = (y + here[1] - spot[1] - page.grid[1]) / density
        return gx to gy
    }

    // The corner pulled: those whose height follows what's in them take columns, the others any shape, stopped by the edges and the others.
    private fun size(s: Sizing, x: Float, y: Float) {
        val a = arranging ?: return
        val page = home.pageAt(s.page) ?: return
        val d = page.desk ?: return
        val kind = Home.kindOf(s.name)
        val spec = Home.SPECS[kind] ?: return
        val dx = ((x - s.x) / (d.pitch * density)).roundToInt()
        val dy = ((y - s.y) / density).roundToInt()
        val leastW = spec.least.w.coerceAtMost(d.columns)
        val size = if (kind in Home.FITTED) {
            Home.Size(HomeGrid.widened(s.from, s.edge, leastW, dx, { w -> page.tall(s.name, w) }, s.others, d).w, 0)
        } else {
            val st = HomeGrid.stretched(s.from, s.edge, leastW, spec.least.h, dx, dy, s.others, d)
            Home.Size(st.w, if (st.stopped) 0 else st.h)
        }
        if (size == s.last) return
        s.last = size
        a.resize(s.name, page.cls, size)
        host.refresh()
    }

    private fun dropHeld(x: Float, y: Float) {
        val h = held ?: return
        val a = arranging ?: return
        if (hot) {
            a.remove(h.name)
            if (home.chosen == h.name) home.chosen = null
            settled()
            return
        }
        val page = home.current ?: return
        val d = page.desk ?: return
        val (gx, gy) = grid(page, x - h.grabX + h.outline.left, y - h.grabY + h.outline.top) ?: return
        // The box's top left, from where the picture's top left is now.
        val col = ((gx - pxToDp(h.outline.left)) / d.pitch).roundToInt()
        val top = (gy - pxToDp(h.outline.top)).roundToInt()
        val others = page.layout?.laid.orEmpty().filterKeys { it != h.name }.values.map { it.box }
        val fitted = Home.kindOf(h.name) in Home.FITTED
        val fill = !fitted && a.now.size[h.name]?.get(page.cls)?.h == 0
        val least = Home.SPECS[Home.kindOf(h.name)]?.least?.h ?: h.box.h
        val box = HomeGrid.room(h.box.w, h.box.h.coerceAtMost(d.height), col, top, others, d)
            ?: if (fill || !fitted) HomeGrid.room(h.box.w, least, col, top, others, d) else null
        if (box == null) {
            host.notice(context.getString(R.string.home_no_room), Nihil.DISARM)
            settled()
            return
        }
        // Too tall for there: it gives up height, as a page does on its own.
        if (!fill && !fitted && box.h != h.box.h) a.resize(h.name, page.cls, Home.Size(box.w, box.h))
        a.move(h.name, home.page, page.cls, box, d.height, fill, HomeGrid.anchor(box, d.height).edge)
        settled()
    }

    private fun pxToDp(px: Int): Float = px / density

    private fun dropApp() {
        val p = app ?: return
        val a = arranging ?: return
        val list = into
        val box = outlined
        when {
            hot -> a.removeApp(p.key, p.list)
            list != null -> a.moveApp(p.key, p.list, list.name, intoAt ?: Int.MAX_VALUE)
            box != null -> {
                val page = home.current
                val d = page?.desk
                if (page != null && d != null) a.dropApp(p.key, p.list, home.page, page.cls, box, d.height)
            }
        }
        settled()
    }

    // Let go: what was in the finger is drawn where it is now, and a page left past the last goes unless something went there.
    private fun settled() {
        extra = false
        host.refresh()
    }

    private fun drop() {
        removeCallbacks(flip)
        side = 0
        app?.let { a ->
            (home.widget(a.list) as? AppsWidget)?.hide(null)
            into?.gap(null, null)
            home.current?.widgets?.filterIsInstance<AppsWidget>()?.forEach { it.gap(null, null) }
        }
        val wasHeld = held != null || app != null
        held = null
        app = null
        into = null
        intoAt = null
        outlined = null
        sizing = null
        paging = false
        scrolling = false
        target = null
        home.lifted = null
        if (wasHeld) {
            bin(false, false)
            binning?.cancel()
            binned = 0f
            cross.visibility = View.INVISIBLE
            home.dotsShown(true)
            if (extra) {
                extra = false
                host.refresh()
            }
        }
        invalidate()
    }

    // ---- Drawing -----------------------------------------------------------------------------------

    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val oval = RectF()

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        val box = outlined
        val page = home.current
        if (box != null && page != null) outline(canvas, page, box)
        held?.let { h -> ghost(canvas, h.picture, fingerX - h.grabX + h.outline.left, fingerY - h.grabY + h.outline.top, h.outline.width(), h.outline.height(), true) }
        app?.let { a -> ghost(canvas, a.picture, fingerX - a.grabX, fingerY - a.grabY, a.w, a.h, false) }
    }

    // In the finger: its picture, a third of it over the cross, towards the finger; its border ink, or red and thicker if it would be lost.
    private fun ghost(canvas: Canvas, picture: Bitmap?, left: Float, top: Float, w: Int, h: Int, card: Boolean) {
        canvas.save()
        val s = 1f - (1f - BINNED) * binned
        canvas.scale(s, s, fingerX, fingerY)
        bitmapPaint.alpha = (255 * (1f - 0.25f * binned)).roundToInt()
        oval.set(left, top, left + w, top + h)
        if (picture != null) canvas.drawBitmap(picture, null, oval, bitmapPaint)
        if (card) {
            val line = if (doom) context.dp(3f) else context.dp(1f)
            border.color = if (doom) Nihil.SIGNAL else Nihil.INK
            border.strokeWidth = line
            oval.inset(line / 2, line / 2)
            val r = context.dp(Nihil.Radius.DRAWER)
            canvas.drawRoundRect(oval, r, r, border)
        }
        canvas.restore()
    }

    // The list an app let go here would make.
    private fun outline(canvas: Canvas, page: HomePage, box: HomeGrid.Box) {
        val d = page.desk ?: return
        getLocationOnScreen(here)
        page.getLocationOnScreen(spot)
        val left = spot[0] - here[0] + page.grid[0] + box.x * d.pitch * density
        val top = spot[1] - here[1] + page.grid[1] + box.y * density
        oval.set(left, top, left + HomeGrid.width(box.w, d) * density, top + box.h * density)
        border.color = Nihil.INK
        border.strokeWidth = context.dp(1f)
        val r = context.dp(Nihil.Radius.DRAWER)
        canvas.drawRoundRect(oval, r, r, border)
    }

    private fun paintDone(armed: Boolean) {
        // Armed, as the shell's: its ring red, "Again to delete" over it, no LED.
        done.set(if (armed) Nihil.SURFACE else Nihil.INK, if (armed) Nihil.SIGNAL else Nihil.INK, if (armed) Nihil.INK else Nihil.VOID)
        val delete = context.againTo(context.getString(R.string.home_delete))
        done.contentDescription = if (armed) delete else context.getString(R.string.home_done)
        if (armed) host.notice(delete, Nihil.DISARM)
    }

    private fun paintCross(hot: Boolean, doom: Boolean) {
        cross.shape = if (doom) LineIcon.Shape.TRASH else LineIcon.Shape.CLOSE
        cross.set(Nihil.VOID, if (doom) Nihil.SIGNAL else if (hot) Nihil.INK else Nihil.LINE, if (doom) Nihil.SIGNAL else if (hot) Nihil.INK else Nihil.DIM)
    }

    // ---- Without a finger: the keyboard and TalkBack ------------------------------------------------

    private enum class Op(val label: Int) {
        LEFT(R.string.home_move_left),
        RIGHT(R.string.home_move_right),
        UP(R.string.home_move_up),
        DOWN(R.string.home_move_down),
        WIDER(R.string.home_wider),
        NARROWER(R.string.home_narrower),
        TALLER(R.string.home_taller),
        SHORTER(R.string.home_shorter),
        NEXT_PAGE(R.string.home_next_page),
        PREVIOUS_PAGE(R.string.home_previous_page),
        REMOVE(R.string.home_remove),
    }

    /** A key while arranging: true if it did something. */
    fun key(event: KeyEvent): Boolean {
        if (arranging == null) return false
        val chosen = home.chosen?.takeIf { name -> home.current?.widgets?.any { it.name == name } == true }
        val on = keyed
        val does = Keys.onArranging(event.keyCode, event.isShiftPressed, event.isCtrlPressed, chosen != null, onKey = on != null)
        val once = event.repeatCount == 0
        when (does) {
            Keys.Edit.NOTHING -> return false
            Keys.Edit.PRESS -> if (once && on != null) on.performClick()
            Keys.Edit.NEXT, Keys.Edit.PREVIOUS -> choose(if (does == Keys.Edit.NEXT) 1 else -1)
            Keys.Edit.APPLY -> if (once) apply()
            Keys.Edit.DISCARD -> if (once) discard()
            Keys.Edit.REMOVE -> if (once && chosen != null) act(chosen, Op.REMOVE)
            Keys.Edit.PAGE_NEXT, Keys.Edit.PAGE_PREVIOUS -> {
                val op = if (does == Keys.Edit.PAGE_NEXT) Op.NEXT_PAGE else Op.PREVIOUS_PAGE
                if (chosen != null && on == null) {
                    act(chosen, op)
                } else {
                    ring(null)
                    home.show(home.page + if (op == Op.NEXT_PAGE) 1 else -1)
                }
            }
            else -> if (chosen != null) {
                act(chosen, when (does) {
                    Keys.Edit.LEFT -> Op.LEFT
                    Keys.Edit.RIGHT -> Op.RIGHT
                    Keys.Edit.UP -> Op.UP
                    Keys.Edit.DOWN -> Op.DOWN
                    Keys.Edit.WIDER -> Op.WIDER
                    Keys.Edit.NARROWER -> Op.NARROWER
                    Keys.Edit.TALLER -> Op.TALLER
                    else -> Op.SHORTER
                })
            }
        }
        return true
    }

    // The keyboard's ring goes through what's on the page, then +, the cross (with one ringed, for it) and ✓.
    private fun choose(by: Int) {
        val names = home.current?.widgets?.map { it.name }.orEmpty()
        val chosen = home.chosen?.takeIf { it in names }
        val stops: List<Any> = names + listOfNotNull(plus, cross.takeIf { chosen != null }, done)
        val at = stops.indexOf(keyed ?: chosen)
        val next = stops[if (at < 0) (if (by > 0) 0 else stops.size - 1) else (at + by + stops.size) % stops.size]
        if (next is RoundKey) {
            ring(next)
        } else {
            ring(null)
            home.chosen = next as String
        }
    }

    /** The key the keyboard's ring is on, if it's on one; the cross shows while it is, for what's ringed. */
    private var keyed: RoundKey? = null

    private fun ring(key: RoundKey?) {
        if (keyed === key) return
        keyed?.ringed = false
        keyed = key
        key?.ringed = true
        if (held != null || app != null) return
        // The cross stands where the dots are, as it does while something is in the finger.
        cross.visibility = if (key === cross) View.VISIBLE else View.INVISIBLE
        home.dotsShown(key !== cross)
    }

    /** One step of [op] for [name], as the finger would have done it. True if it moved. */
    private fun act(name: String, op: Op): Boolean {
        val a = arranging ?: return false
        val pageIndex = a.now.page[name] ?: return false
        val page = home.pageAt(pageIndex) ?: return false
        val d = page.desk ?: return false
        val laid = page.layout?.laid?.get(name) ?: return false
        val box = laid.box
        val cls = page.cls
        val edge = page.edgeOf(name)
        val others = page.layout?.laid.orEmpty().filterKeys { it != name }.values.map { it.box }
        val kind = Home.kindOf(name)
        val spec = Home.SPECS[kind] ?: return false
        val fitted = kind in Home.FITTED
        val fill = !fitted && a.now.size[name]?.get(cls)?.h == 0
        val leastW = spec.least.w.coerceAtMost(d.columns)
        fun moveTo(b: HomeGrid.Box, p: Int) = a.move(name, p, cls, b, d.height, fill, HomeGrid.anchor(b, d.height).edge)
        when (op) {
            Op.LEFT, Op.RIGHT, Op.UP, Op.DOWN -> {
                val way = when (op) {
                    Op.LEFT -> HomeGrid.Way.LEFT
                    Op.RIGHT -> HomeGrid.Way.RIGHT
                    Op.UP -> HomeGrid.Way.UP
                    else -> HomeGrid.Way.DOWN
                }
                moveTo(HomeGrid.step(box, way, others, d) ?: return false, pageIndex)
            }
            Op.WIDER, Op.NARROWER -> {
                val by = if (op == Op.WIDER) 1 else -1
                val size = if (fitted) {
                    Home.Size(HomeGrid.widened(box, edge, leastW, by, { w -> page.tall(name, w) }, others, d).w, 0)
                } else {
                    val st = HomeGrid.stretched(box, edge, leastW, spec.least.h, by, 0, others, d)
                    Home.Size(st.w, if (st.stopped) 0 else st.h)
                }
                if (size.w == box.w) return false
                a.resize(name, cls, size)
            }
            Op.TALLER, Op.SHORTER -> {
                if (fitted) return false
                val st = HomeGrid.stretched(box, edge, leastW, spec.least.h, 0, if (op == Op.TALLER) HomeGrid.NUDGE else -HomeGrid.NUDGE, others, d)
                if (st.h == box.h && st.stopped == fill) return false
                a.resize(name, cls, Home.Size(st.w, if (st.stopped) 0 else st.h))
            }
            Op.NEXT_PAGE, Op.PREVIOUS_PAGE -> {
                val to = pageIndex + if (op == Op.NEXT_PAGE) 1 else -1
                if (to < 0) return false
                val there = home.pageAt(to)?.layout?.laid.orEmpty().filterKeys { it != name }.values.map { it.box }
                val h = box.h.coerceAtMost(d.height)
                val b = HomeGrid.column(box.w, h, there, d) ?: HomeGrid.column(box.w, if (fitted) h else spec.least.h, there, d)
                if (b == null) {
                    host.notice(context.getString(R.string.home_no_room), Nihil.DISARM)
                    return false
                }
                moveTo(b, to)
                host.refresh()
                home.show(to)
                return true
            }
            Op.REMOVE -> {
                a.remove(name)
                if (home.chosen == name) home.chosen = null
                if (keyed === cross) ring(null)
            }
        }
        host.refresh()
        return true
    }

    /** What TalkBack can do with [widget] while arranging, and what it then says of it. */
    private inner class Actions(private val widget: Widget) : AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            val fitted = widget.kind in Home.FITTED
            for (op in Op.entries) {
                if (fitted && (op == Op.TALLER || op == Op.SHORTER)) continue
                info.addAction(AccessibilityAction(op.label, context.getString(op.label)))
            }
            info.stateDescription = state()
        }

        override fun performAccessibilityAction(host: View, action: Int, args: Bundle?): Boolean {
            val op = Op.entries.firstOrNull { it.label == action } ?: return super.performAccessibilityAction(host, action, args)
            val before = arranging?.now?.page?.get(widget.name)
            val moved = act(widget.name, op)
            val after = arranging?.now?.page?.get(widget.name)
            if (moved && after != null && after != before) {
                @Suppress("DEPRECATION")
                host.announceForAccessibility(context.getString(R.string.home_page, after + 1, home.count))
            }
            host.stateDescription = state()
            return moved
        }

        // How many columns it takes, and on which page.
        private fun state(): String {
            val a = arranging ?: return ""
            val page = a.now.page[widget.name] ?: return ""
            val w = home.pageAt(page)?.layout?.laid?.get(widget.name)?.box?.w ?: return ""
            return context.resources.getQuantityString(R.plurals.home_columns, w, w) + ", " + context.getString(R.string.home_page, page + 1, home.count)
        }
    }

    /** TalkBack's Move to…, done: the app to the end of [to], or to a new list on the page in sight. */
    fun moveApp(from: String, key: String, to: String?) {
        val a = arranging ?: return
        if (to != null) {
            a.moveApp(key, from, to, Int.MAX_VALUE)
        } else {
            val page = home.current ?: return
            val d = page.desk ?: return
            val spec = Home.SPECS.getValue("apps")
            val others = page.layout?.laid.orEmpty().values.map { it.box }
            val w = HomeGrid.span(spec.natural.w.toFloat(), d)
            val box = HomeGrid.column(w, spec.least.h, others, d)
            if (box != null) {
                a.dropApp(key, from, home.page, page.cls, box, d.height)
            } else {
                val next = Home.pages(a.now)
                a.dropApp(key, from, next, page.cls, HomeGrid.Box(0, 0, w, spec.least.h), d.height)
                home.show(next)
            }
        }
        host.refresh()
    }

    /** The catalog's choice: on the page in sight where there's room, or on a new page at the end; one of a kind already on, its page. */
    fun add(kind: String, given: Map<String, Any> = emptyMap()) {
        val a = arranging ?: return
        if (kind !in Home.SEVERAL && kind in a.now.on) {
            home.show(a.now.page[kind] ?: 0)
            home.chosen = kind
            return
        }
        val page = home.current ?: return
        val d = page.desk ?: return
        val cls = page.cls
        val spec = Home.SPECS[kind] ?: return
        val fitted = kind in Home.FITTED
        val kept = a.now.size[kind]?.get(cls)
        val w = (kept?.w ?: HomeGrid.span(spec.natural.w.toFloat(), d)).coerceIn(spec.least.w.coerceAtMost(d.columns), d.columns)
        val h = if (fitted) page.tall(kind, w) else kept?.h?.takeIf { it > 0 } ?: spec.natural.h
        val others = page.layout?.laid.orEmpty().filterKeys { it != kind }.values.map { it.box }
        val place = a.now.at[kind]?.get(cls)
        var pageIndex = home.page
        var box = place?.let { HomeGrid.spot(it, w, h, d) }?.let { HomeGrid.room(w, h, it.x, it.y, others, d) } ?: HomeGrid.column(w, h, others, d)
        if (box == null) {
            pageIndex = Home.pages(a.now)
            box = HomeGrid.column(w, h.coerceAtMost(d.height), emptyList(), d) ?: return
        }
        val opts: Map<String, Any> = if (kind == "apps") mapOf("keys" to emptyList<String>()) else given
        val name = a.add(kind, pageIndex, cls, box, d.height, Home.Size(w, if (fitted) 0 else h), opts)
        extra = false
        host.refresh()
        home.show(pageIndex)
        home.chosen = name
    }

    private companion object {
        const val FOOT = 22
        const val SIDE = 38
        const val CROSS = 56
        // The + and the ✓ are drawn 40 across in their 48, and kept 12 from the pages over them.
        const val DRAWN = 40
        const val CLEAR = 12
        const val EDGE = 32
        const val FIRST_FLIP = 500L
        const val NEXT_FLIP = 700L
        const val BINNED = 0.35f
        const val MOST_PIXELS = 4_000_000f
    }
}
