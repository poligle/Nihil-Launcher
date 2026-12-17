package com.nihilshell.launcher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import kotlin.math.roundToInt

/**
 * A round key of the desktop's, [size] dp across in the middle of its view, which can be larger to the
 * touch: its fill, its ring and its icon, and the keyboard's ring round it while it has the focus or is
 * [ringed].
 */
class RoundKey(context: Context, shape: LineIcon.Shape, private val size: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var fill = Nihil.VOID
    private var ring = Nihil.LINE
    private var ink = Nihil.INK

    var shape: LineIcon.Shape = shape
        set(value) {
            field = value
            invalidate()
        }

    /** Where the keyboard is when it isn't Android's focus that says so. */
    var ringed = false
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    init {
        isFocusable = true
        isClickable = true
        defaultFocusHighlightEnabled = false
    }

    fun set(fill: Int, ring: Int, ink: Int) {
        this.fill = fill
        this.ring = ring
        this.ink = ink
        invalidate()
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        invalidate()
    }

    override fun getAccessibilityClassName(): CharSequence = BUTTON

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = context.dp(size / 2f)
        val line = context.dp(1f)
        paint.style = Paint.Style.FILL
        paint.color = fill
        canvas.drawCircle(cx, cy, r, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = line
        paint.color = ring
        canvas.drawCircle(cx, cy, r - line / 2, paint)
        if (isFocused || ringed) {
            paint.strokeWidth = context.dp(2f)
            paint.color = Nihil.INK
            canvas.drawCircle(cx, cy, r + context.dp(3f), paint)
        }
        val icon = LineIcon(shape, ink)
        val half = (r * if (size > 48) 0.43f else 0.5f).roundToInt()
        icon.setBounds((cx - half).roundToInt(), (cy - half).roundToInt(), (cx + half).roundToInt(), (cy + half).roundToInt())
        icon.draw(canvas)
    }
}
