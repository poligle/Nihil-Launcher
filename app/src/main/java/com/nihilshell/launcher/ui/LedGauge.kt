package com.nihilshell.launcher.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.math.roundToInt

/** LEDs in a row, [dot] across and [space] apart: the battery's on the home, the volume's in the deck. */
class LedGauge(
    context: Context,
    count: Int = 10,
    private val warns: Boolean = true,
    dot: Float = 5f,
    space: Float = 3.5f,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val size = context.dp(dot)
    private val gap = context.dp(space)
    private var glow = FloatArray(count)

    var count = count
        set(value) {
            if (field == value) return
            field = value
            glow = FloatArray(value)
            head = -1
            requestLayout()
            invalidate()
        }
    private var head = -1
    private var lastFrame = 0L
    private var lastStep = 0L
    private var running = false

    init {
        // Its level is always said in words beside it.
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    var level = 0
        private set
    var charging = false
        private set

    fun set(level: Int, charging: Boolean) {
        if (level == this.level && charging == this.charging) return
        this.level = level.coerceIn(0, 100)
        this.charging = charging
        if (!scanning) head = -1
        update()
        invalidate()
    }

    private val lit: Int get() = if (level <= 0) 0 else (level / (100f / count)).roundToInt().coerceIn(1, count)

    val low: Boolean get() = warns && !charging && level <= 15

    private val scanning: Boolean get() = charging && lit < count

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        setMeasuredDimension((count * size + (count - 1) * gap).roundToInt(), size.roundToInt())

    override fun onDraw(canvas: Canvas) {
        val now = android.os.SystemClock.uptimeMillis()
        if (running) {
            if (now - lastStep >= STEP) {
                lastStep = now
                head = if (head < lit || head >= count - 1) lit else head + 1
            }
        }
        val dt = if (lastFrame == 0L) 1000L else (now - lastFrame).coerceAtMost(1000L)
        lastFrame = now
        var moving = false
        for (i in 0 until count) {
            val target = if (i < lit || (running && i == head)) 1f else 0f
            val change = if (moving) dt.toFloat() / Nihil.FAST else 1f
            glow[i] = if (glow[i] < target) minOf(target, glow[i] + change) else maxOf(target, glow[i] - change)
            if (glow[i] != target) moving = true
        }
        val r = size / 2
        val on = if (low) Nihil.SIGNAL else Nihil.INK
        for (i in 0 until count) {
            val cx = r + i * (size + gap)
            paint.color = blend(Nihil.OFF, on, glow[i])
            canvas.drawCircle(cx, r, r * (0.62f + 0.38f * glow[i]), paint)
        }
        // Between steps nothing moves: the next frame is the next step, not every vsync.
        if (moving) postInvalidateOnAnimation() else if (running) postInvalidateDelayed((STEP - (now - lastStep)).coerceIn(1L, STEP))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        update()
    }

    override fun onDetachedFromWindow() {
        running = false
        super.onDetachedFromWindow()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        update(isVisible)
    }

    private fun update(visible: Boolean = isShown) {
        val want = scanning && visible && isAttachedToWindow && moving
        if (want == running) return
        running = want
        if (!running) head = -1
        lastFrame = 0L
        invalidate()
    }

    private companion object {
        const val STEP = 500L
    }
}
