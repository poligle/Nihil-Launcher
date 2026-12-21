package com.nihilshell.launcher.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup

/** Its children side by side, [gap] apart; those that don't fit on the line go on to the next, as words do. */
class Flow(context: Context, private val gap: Int) : ViewGroup(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val unbounded = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED
        val room = if (unbounded) Int.MAX_VALUE / 2 else MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        var x = 0
        var top = 0
        var line = 0
        var widest = 0
        for (child in shown()) {
            measureChild(child, widthMeasureSpec, heightMeasureSpec)
            if (x > 0 && x + gap + child.measuredWidth > room) {
                top += line + gap
                x = 0
                line = 0
            }
            if (x > 0) x += gap
            x += child.measuredWidth
            line = maxOf(line, child.measuredHeight)
            widest = maxOf(widest, x)
        }
        setMeasuredDimension(
            resolveSize(widest + paddingLeft + paddingRight, widthMeasureSpec),
            resolveSize(top + line + paddingTop + paddingBottom, heightMeasureSpec),
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val room = r - l - paddingLeft - paddingRight
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        var x = 0
        var top = paddingTop
        var line = 0
        for (child in shown()) {
            val w = child.measuredWidth
            if (x > 0 && x + gap + w > room) {
                top += line + gap
                x = 0
                line = 0
            }
            if (x > 0) x += gap
            val left = if (rtl) r - l - paddingRight - x - w else paddingLeft + x
            child.layout(left, top, left + w, top + child.measuredHeight)
            x += w
            line = maxOf(line, child.measuredHeight)
        }
    }

    private fun shown(): List<View> = (0 until childCount).map(::getChildAt).filter { it.visibility != View.GONE }
}
