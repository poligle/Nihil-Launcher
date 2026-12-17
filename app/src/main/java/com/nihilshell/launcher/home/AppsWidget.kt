package com.nihilshell.launcher.home

import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.Entry
import com.nihilshell.launcher.core.IconStyle
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.EASE
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.ReorderGrid
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.bindIcon
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.lp
import com.nihilshell.launcher.ui.mono
import com.nihilshell.launcher.ui.moving
import com.nihilshell.launcher.ui.ripple
import com.nihilshell.launcher.ui.text

/**
 * A list of apps and sites, as the favourites always were: rows from the foot of its box up, the scrim
 * behind them from the first down (drawn by its page), held to be put in order. It keeps its apps by
 * their keys in home.json; there can be several, on any page.
 */
class AppsWidget(context: Context, name: String, private val host: Host) : Widget(context, name) {
    private val fonts = Nihil.fonts(context)
    val grid = ReorderGrid(context, 1, context.dp(52))
    private val holder = FrameLayout(context)
    private val scroll = object : ScrollView(context) {
        override fun getBottomFadingEdgeStrength(): Float = 0f
    }.apply {
        isVerticalScrollBarEnabled = false
        isFillViewport = true
        overScrollMode = View.OVER_SCROLL_NEVER
        isVerticalFadingEdgeEnabled = true
        setFadingEdgeLength(context.dp(56))
        outlineProvider = ViewOutlineProvider.BOUNDS
        clipToOutline = true
        isNestedScrollingEnabled = true
    }
    private val empty = context.mono(context.getString(R.string.favorites_empty), color = Nihil.INK)
    var keys: List<String> = emptyList()
        private set
    private var foot = 0
    private var editing = false
    private var hidden: Int? = null
    private var gapFrom: Int? = null
    private var gapAt: Int? = null

    override val view = FrameLayout(context)

    init {
        holder.addView(grid, lp(MATCH, WRAP, Gravity.BOTTOM))
        scroll.addView(holder, ViewGroup.LayoutParams(MATCH, WRAP))
        view.addView(scroll, lp(MATCH, MATCH))
        view.addView(empty, lp(MATCH, WRAP, Gravity.BOTTOM))
        grid.onReorder = { from, to ->
            val order = keys.toMutableList()
            order.add(to, order.removeAt(from))
            keys = order
            host.order(name, order)
        }
        // Held and moved, a row goes with the finger into arranging the home, to this list or another.
        grid.onLift = { row, rawX, rawY ->
            val i = grid.indexOfChild(row)
            i in keys.indices && host.lift(name, keys[i], row, rawX, rawY)
        }
        view.contentDescription = label()
        pad()
        // The shade follows the first row: no shadow on the text, the scrim behind it.
        val moved = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> (view.parent as? View)?.invalidate() }
        for (v in listOf(scroll, grid, empty)) v.addOnLayoutChangeListener(moved)
        scroll.setOnScrollChangeListener { _, _, _, _, _ -> (view.parent as? View)?.invalidate() }
    }

    fun set(entries: List<Entry>, icons: Boolean, style: IconStyle) {
        grid.removeAllViews()
        keys = entries.map { it.key }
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
                    host.menu(entry, this, name)
                    grid.arm(this) { host.closeMenu() }
                    true
                }
            }
            grid.movable(row)
            if (icons) {
                val icon = ImageView(context)
                icon.bindIcon(entry, size, style)
                row.addView(icon, llp(size, size).apply { marginEnd = context.dp(16) })
            }
            val label = context.text(entry.label, Nihil.Text.HEADING, Nihil.INK, fonts.sans, -0.01f).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            row.addView(label, llp(WRAP, WRAP))
            grid.addView(row)
        }
        rows()
        // Made again while one of them is in the finger: still away, and the room still made.
        hidden?.let { grid.getChildAt(it)?.visibility = View.INVISIBLE }
        shift(animate = false)
    }

    /** The row in the finger, away from the list meanwhile; null, none. */
    fun hide(index: Int?) {
        hidden?.let { grid.getChildAt(it)?.visibility = View.VISIBLE }
        hidden = index
        index?.let { grid.getChildAt(it)?.visibility = View.INVISIBLE }
    }

    override fun holds(x: Float, y: Float): Boolean = false

    // Its box, without what goes on behind the frame under it.
    override fun outline(out: Rect) = out.set(0, 0, view.width, view.height - foot)

    override fun arranging(on: Boolean) {
        editing = on
        rows()
    }

    // While arranging, TalkBack moves a row to another list as the finger does.
    private fun rows() {
        for (i in 0 until grid.childCount) {
            val row = grid.getChildAt(i)
            val key = keys.getOrNull(i) ?: continue
            row.accessibilityDelegate = if (!editing) null else object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.addAction(AccessibilityAction(R.string.home_move_to, context.getString(R.string.home_move_to)))
                }

                override fun performAccessibilityAction(v: View, action: Int, args: Bundle?): Boolean {
                    if (action != R.string.home_move_to) return super.performAccessibilityAction(v, action, args)
                    this@AppsWidget.host.moveTo(name, key, v)
                    return true
                }
            }
        }
    }

    /** The row at (x, y) of its view, or -1. */
    fun rowAt(x: Float, y: Float): Int {
        if (y < scroll.top || y >= scroll.bottom) return -1
        val sx = x - scroll.left - holder.left - grid.left + scroll.scrollX
        val sy = y - scroll.top - holder.top - grid.top + scroll.scrollY
        for (i in 0 until grid.childCount) {
            val row = grid.getChildAt(i)
            if (sx >= row.left && sx < row.right && sy >= row.top && sy < row.bottom) return i
        }
        return -1
    }

    fun row(index: Int): View? = grid.getChildAt(index)

    /**
     * Where a row let go at [y] of its view would go: among the others, as the list puts them in order;
     * [from], the one it came from if it's this list's.
     */
    fun slotAt(y: Float, from: Int?): Int {
        val n = grid.childCount
        val cell = if (n > 0) grid.height / n else context.dp(52)
        val top = scroll.top + holder.top + grid.top - scroll.scrollY
        val at = ((y - top) / cell.coerceAtLeast(1))
        return if (from != null) at.toInt().coerceIn(0, (n - 1).coerceAtLeast(0)) else (at + 0.5f).toInt().coerceIn(0, n)
    }

    /**
     * Room made for one coming in at [at], as the list makes it when its rows are put in order: [from] is
     * the one taken out of this list, if it was, whose place closes up; null [at], none coming here.
     */
    fun gap(from: Int?, at: Int?) {
        if (from == gapFrom && at == gapAt) return
        gapFrom = from
        gapAt = at
        shift(animate = moving)
    }

    private fun shift(animate: Boolean) {
        val from = gapFrom
        val at = gapAt
        val n = grid.childCount
        val cell = if (n > 0) grid.height / n else 0
        for (i in 0 until n) {
            val row = grid.getChildAt(i)
            val by = when {
                at == null -> 0
                from != null && from < at && i in (from + 1)..at -> -cell
                from != null && from > at && i in at until from -> cell
                from == null && i < at -> -cell
                else -> 0
            }
            if (animate) row.animate().translationY(by.toFloat()).setDuration(Nihil.FAST).setInterpolator(EASE).start() else row.translationY = by.toFloat()
        }
    }

    override fun foot(foot: Int) {
        if (this.foot == foot) return
        this.foot = foot
        pad()
    }

    // The rows 16 dp in from the frame and 24 from its right, as they always were: 2 and 10 inside the box.
    private fun pad() {
        holder.setPadding(context.dp(ROW_IN), 0, context.dp(ROW_OUT), foot)
        empty.setPadding(context.dp(ROW_OUT), 0, context.dp(ROW_OUT), foot + context.dp(12))
    }

    /** Where the first row in sight begins, or the line said when there are none, in the view's pixels. */
    fun shadeFrom(): Float {
        if (grid.childCount == 0) return empty.top.toFloat()
        val first = (0 until grid.childCount).minOf { grid.getChildAt(it).top }
        val top = scroll.top + holder.top + grid.top + first - scroll.scrollY
        return maxOf(top, scroll.top).toFloat()
    }

    override fun solidAt(x: Float, y: Float): Boolean {
        val sx = x - scroll.left - holder.left - grid.left + scroll.scrollX
        val sy = y - scroll.top - holder.top - grid.top + scroll.scrollY
        if (y < scroll.top || y >= scroll.bottom) return false
        for (i in 0 until grid.childCount) {
            val row = grid.getChildAt(i)
            if (sx >= row.left && sx < row.right && sy >= row.top && sy < row.bottom) return true
        }
        return false
    }

    override fun scrollsAt(x: Float, y: Float, dy: Float): Boolean =
        y >= scroll.top && y < scroll.bottom && scroll.canScrollVertically(if (dy < 0) 1 else -1)

    private companion object {
        const val ROW_IN = 2
        const val ROW_OUT = 10
    }
}
