package com.nihilshell.launcher.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Shader
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import com.nihilshell.launcher.core.Home
import com.nihilshell.launcher.core.HomeGrid
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.dp
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * One page of the home: each thing in the box [Home.place] gives it on the grid of this window, the
 * places it had none for kept as the shell's settle() keeps them. Taller than the window when what's on
 * it doesn't fit, and then it scrolls ([Scroll]).
 */
class HomePage(context: Context, private val home: Pages) : ViewGroup(context) {
    /** What the pages share: the state, the widgets by name, the frame's edges in pixels. */
    interface Pages {
        val state: Home.State
        fun widget(name: String): Widget?
        val edges: IntArray
        val shaded: Boolean
        /** The places and sizes [placed] found for [names], where they had none in this class, to keep. */
        fun settle(names: Collection<String>, placed: Home.State)
    }

    var index = 0
    private var viewW = 0
    private var viewH = 0
    var desk: HomeGrid.Desk? = null
        private set
    var wide = false
        private set
    var layout: HomeGrid.Layout? = null
        private set
    private var shown: List<Widget> = emptyList()
    private val boxes = HashMap<String, IntArray>()
    private val density = resources.displayMetrics.density

    /** Where the grid starts and ends on this page, in pixels: left, top, right, bottom. */
    val grid = IntArray(4)

    init {
        clipChildren = false
        clipToPadding = false
        setWillNotDraw(false)
    }

    /** The widgets on this page, in the order they were turned on. */
    fun show(widgets: List<Widget>) {
        if (widgets == shown) return
        for (w in shown) if (w !in widgets && w.view.parent === this) removeView(w.view)
        for (w in widgets) {
            (w.view.parent as? ViewGroup)?.takeIf { it !== this }?.removeView(w.view)
            if (w.view.parent == null) addView(w.view)
        }
        shown = widgets
        requestLayout()
    }

    val widgets: List<Widget> get() = shown

    fun viewport(width: Int, height: Int) {
        viewW = width
        viewH = height
    }

    private val needs = object : Home.Needs {
        override fun natural(kind: String) = Home.SPECS[kind]?.natural ?: Home.Size(372, 160)
        override fun least(kind: String) = Home.SPECS[kind]?.least ?: Home.Size(1, 48)
        override fun tall(name: String, w: Int): Int {
            val d = desk ?: return 0
            val widget = home.widget(name) ?: return 0
            return ceil(widget.tall((HomeGrid.width(w, d) * density).roundToInt()) / density).toInt()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = if (viewW > 0) viewW else MeasureSpec.getSize(widthMeasureSpec)
        val h = if (viewH > 0) viewH else MeasureSpec.getSize(heightMeasureSpec)
        val e = home.edges
        val d = HomeGrid.desk(w / density, h / density, floatArrayOf(e[0] / density, e[1] / density, e[2] / density, e[3] / density), resources.configuration.fontScale)
        desk = d
        wide = w > h
        grid[0] = e[0] + context.dp(HomeGrid.SIDE)
        grid[1] = e[1] + context.dp(HomeGrid.SIDE)
        grid[2] = w - e[2] - context.dp(HomeGrid.SIDE)
        grid[3] = h - e[3] - context.dp(HomeGrid.FOOT)
        val all = home.state
        // Only what this NIHIL can show: one from a later version keeps its places for when it can.
        val seen = all.copy(on = all.on.filter { home.widget(it) != null })
        val placed = Home.place(seen, index, d, wide, needs)
        layout = placed.layout
        if (placed.state.at != all.at || placed.state.size != all.size) {
            val names = placed.layout.laid.keys.toList()
            post { home.settle(names, placed.state) }
        }
        boxes.clear()
        val extended = placed.layout.height > d.height
        for (widget in shown) {
            val laid = placed.layout.laid[widget.name] ?: continue
            val b = laid.box
            val left = grid[0] + (b.x * d.pitch * density).roundToInt()
            val right = if (b.right == d.columns) grid[2] else grid[0] + ((b.x * d.pitch + HomeGrid.width(b.w, d)) * density).roundToInt()
            val top = grid[1] + (b.y * density).roundToInt()
            val atFoot = !laid.below && b.bottom == d.height
            val bottom = if (atFoot) grid[3] else grid[1] + (b.bottom * density).roundToInt()
            // At the foot of a page that doesn't scroll, a list goes on behind the frame to the screen's edge.
            val foot = if (atFoot && !extended && widget is AppsWidget) h - grid[3] else 0
            widget.foot(foot)
            boxes[widget.name] = intArrayOf(left, top, right, bottom + foot)
            widget.view.measure(MeasureSpec.makeMeasureSpec(right - left, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(bottom + foot - top, MeasureSpec.EXACTLY))
        }
        val more = if (extended) ((placed.layout.height - d.height) * density).roundToInt() else 0
        setMeasuredDimension(w, h + more)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        for (widget in shown) {
            val box = boxes[widget.name]
            if (box == null) {
                widget.view.layout(0, 0, 0, 0)
                continue
            }
            widget.view.layout(box[0], box[1], box[2], box[3])
        }
    }

    /** The box a widget was laid in, in this page's pixels: left, top, right, bottom. */
    fun boxOf(name: String): IntArray? = boxes[name]

    private val scrim = Paint()

    // Behind each list, the scrim from its first row down, fading in above it and, beside a card, from the side.
    override fun dispatchDraw(canvas: Canvas) {
        if (home.shaded) for (widget in shown) if (widget is AppsWidget) shade(canvas, widget)
        super.dispatchDraw(canvas)
    }

    private fun shade(canvas: Canvas, list: AppsWidget) {
        val v = list.view
        if (v.width == 0) return
        val fade = context.dp(FADE.toFloat())
        val full = v.top + list.shadeFrom()
        val start = full - fade
        val d = desk ?: return
        val box = layout?.laid?.get(list.name)?.box
        val side = if (box != null && box.x > 0) v.left - context.dp(HomeGrid.SIDE).toFloat() else 0f
        val from = if (side > 0) side - fade else 0f
        val rising = LinearGradient(0f, start, 0f, full, 0, Nihil.SCRIM, Shader.TileMode.CLAMP)
        scrim.shader = if (side <= 0) rising else ComposeShader(
            rising,
            LinearGradient(from, 0f, side + context.dp(8f), 0f, 0, 0xFF000000.toInt(), Shader.TileMode.CLAMP),
            PorterDuff.Mode.DST_IN,
        )
        val right = if (box == null || box.right >= d.columns) width.toFloat() else v.right + context.dp(HomeGrid.SIDE).toFloat()
        canvas.drawRect(from.coerceAtLeast(0f), start, right, height.toFloat(), scrim)
    }

    /** A page that scrolls when what's on it is taller than the window. */
    class Scroll(context: Context, val page: HomePage) : ScrollView(context) {
        init {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            clipChildren = false
            addView(page, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            page.viewport(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }

    private companion object {
        const val FADE = 56
    }
}
