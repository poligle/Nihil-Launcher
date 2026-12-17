package com.nihilshell.launcher.home

import android.content.Context
import android.view.View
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
    }

    val kind: String get() = Home.kindOf(name)

    abstract val view: View

    /** How tall it is, in pixels, [width] pixels wide. */
    open fun tall(width: Int): Int {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        return view.measuredHeight
    }

    /** Whether (x, y), in its view's pixels, is on something of it rather than on the home's background. */
    open fun solidAt(x: Float, y: Float): Boolean = true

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

/** The kinds this home can show: one more is one more line here, and its sizes in [Home.SPECS]. */
object Kinds {
    fun make(context: Context, name: String, host: Widget.Host): Widget? = when (Home.kindOf(name)) {
        "clock" -> ClockWidget(context, name, host)
        "apps" -> AppsWidget(context, name, host)
        else -> null
    }
}
