package com.nihilshell.launcher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.math.roundToInt

/** How full something is, as a row of the desktop's 4 dp dots 3 apart: lit in ink, or in red for an [alert]. */
class DotMeter(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dot = context.dp(4f)
    private val gap = context.dp(3f)
    private var value = 0f
    private var alert = false

    init {
        // Its reading is said in words beside it.
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun set(value: Float, alert: Boolean = false) {
        val v = value.coerceIn(0f, 1f)
        if (v == this.value && alert == this.alert) return
        this.value = v
        this.alert = alert
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(getDefaultSize(suggestedMinimumWidth, widthMeasureSpec), resolveSize(dot.roundToInt(), heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val count = maxOf(1, ((width + gap) / (dot + gap)).toInt())
        val lit = (count * value).roundToInt()
        val r = dot / 2
        val cy = height / 2f
        for (i in 0 until count) {
            paint.color = when {
                i >= lit -> Nihil.OFF
                alert -> Nihil.SIGNAL
                else -> Nihil.INK
            }
            val x = r + i * (dot + gap)
            canvas.drawCircle(if (layoutDirection == LAYOUT_DIRECTION_RTL) width - x else x, cy, r, paint)
        }
    }
}
