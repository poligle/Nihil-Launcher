package com.nihilshell.launcher.home

import android.content.Context
import android.graphics.Rect
import android.view.View
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.Entry
import com.nihilshell.launcher.core.Home

/**
 * One thing on the home screen, as the desktop's widgets: a view laid out in the box the grid gives it,
 * and what the grid needs to know of it. Its sizes are [Home.SPECS]; one whose kind is in [Home.FITTED]
 * says how tall it is at a width with [tall]. It works only while its page is in sight and the home is in
 * front ([onShown], [onHidden]): nothing with the screen off, nothing on pages out of sight.
 */
abstract class Widget(val context: Context, val name: String) {
    /** What it asks of the home screen. */
    interface Host {
        fun launch(entry: Entry, from: View)
        fun menu(entry: Entry, from: View, list: String)
        fun openShade()
        fun closeMenu()
        fun order(list: String, keys: List<String>)

        /** A row held and moved: the home is arranged from there, with the row in the finger. False if it can't be. */
        fun lift(list: String, key: String, row: View, rawX: Float, rawY: Float): Boolean

        /** While arranging, without dragging: the lists a row can go to. */
        fun moveTo(list: String, key: String, row: View)
    }

    val kind: String get() = Home.kindOf(name)

    abstract val view: View

    /** What TalkBack takes for the whole of it: its actions go there. */
    open val node: View get() = view

    /** Its name, as TalkBack and the catalog say it: Clock, Apps, Apps 2. */
    fun label(): String = Kinds.label(context, name)

    /** What it draws as itself, in its view's pixels: its border goes round that while arranging. */
    open fun outline(out: Rect) = out.set(0, 0, view.width, view.height)

    /** How tall it is, in pixels, [width] pixels wide. */
    open fun tall(width: Int): Int {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        return view.measuredHeight
    }

    /** Whether (x, y), in its view's pixels, is on something of it rather than on the home's background. */
    open fun solidAt(x: Float, y: Float): Boolean = true

    /** Whether a long press at (x, y) lifts it: on a card, yes; on a list, its rows have their own. */
    open fun holds(x: Float, y: Float): Boolean = solidAt(x, y)

    /** Its options while arranging (a place, a name, a photo); false if it has none. */
    open fun options(): Boolean = false

    /** Whether what's under (x, y) scrolls that way before the home takes the swipe: [dy] < 0, the finger going up. */
    open fun scrollsAt(x: Float, y: Float, dy: Float): Boolean = false

    /** Its box reaches the foot of the grid: [foot] pixels more under it, down to the screen's edge, behind the frame. */
    open fun foot(foot: Int) = Unit

    /** Its page came into sight with the home in front, or went. */
    open fun onShown() = Unit

    open fun onHidden() = Unit

    /** Whether it's being arranged: it then takes no touch of its own, nor its long press. */
    open fun arranging(on: Boolean) = Unit
}

/**
 * The kinds this home can show: one more is a line in [make] and in [LABELS], its sizes in [Home.SPECS],
 * and its place in the catalog ([Catalog]).
 */
object Kinds {
    fun make(context: Context, name: String, host: Widget.Host): Widget? = when (Home.kindOf(name)) {
        "clock" -> ClockWidget(context, name, host)
        "apps" -> AppsWidget(context, name, host)
        else -> null
    }

    val LABELS = mapOf(
        "clock" to R.string.widget_clock,
        "apps" to R.string.widget_apps,
    )

    /** Clock, Apps; the second list Apps 2, as the desktop numbers its photos. */
    fun label(context: Context, name: String): String {
        val kind = Home.kindOf(name)
        val base = LABELS[kind]?.let { context.getString(it) } ?: kind
        val n = Home.number(name)
        return if (n > 1) "$base $n" else base
    }
}
