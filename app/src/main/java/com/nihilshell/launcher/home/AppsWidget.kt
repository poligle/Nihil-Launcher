package com.nihilshell.launcher.home

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.Entry
import com.nihilshell.launcher.core.IconStyle
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.ReorderGrid
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.bindIcon
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.lp
import com.nihilshell.launcher.ui.mono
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
