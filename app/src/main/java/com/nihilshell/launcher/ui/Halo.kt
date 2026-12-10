package com.nihilshell.launcher.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import com.nihilshell.launcher.system.Glyph
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class Halo(private val view: View) {
    private val density = view.resources.displayMetrics.density
    private val ring = Path()
    private val measure = PathMeasure()
    private val piece = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private var perimeter = 0f
    private var corner = 0f

    private var animator: ValueAnimator? = null
    private var still: Runnable? = null
    private var pulse = Glyph.Pulse.NOTIFY
    private var value = 0f

    val running: Boolean get() = animator != null || still != null

    fun setRing(rect: RectF, radius: Float) {
        val r = radius.coerceIn(0f, min(rect.width(), rect.height()) / 2)
        ring.reset()
        ring.moveTo(rect.centerX(), rect.bottom)
        ring.lineTo(rect.left + r, rect.bottom)
        ring.arcTo(RectF(rect.left, rect.bottom - 2 * r, rect.left + 2 * r, rect.bottom), 90f, 90f)
        ring.lineTo(rect.left, rect.top + r)
        ring.arcTo(RectF(rect.left, rect.top, rect.left + 2 * r, rect.top + 2 * r), 180f, 90f)
        ring.lineTo(rect.right - r, rect.top)
        ring.arcTo(RectF(rect.right - 2 * r, rect.top, rect.right, rect.top + 2 * r), 270f, 90f)
        ring.lineTo(rect.right, rect.bottom - r)
        ring.arcTo(RectF(rect.right - 2 * r, rect.bottom - 2 * r, rect.right, rect.bottom), 0f, 90f)
        ring.close()
        measure.setPath(ring, true)
        perimeter = measure.length
        val arc = (PI * r / 2).toFloat()
        corner = (rect.width() / 2 - r) + arc + (rect.height() - 2 * r) + arc + (rect.width() - 2 * r)
        view.invalidate()
    }

    fun play(kind: Glyph.Pulse, onEnd: (() -> Unit)? = null) {
        val old = animator
        animator = null
        old?.removeAllListeners()
        old?.cancel()
        still?.let { view.removeCallbacks(it) }
        still = null
        pulse = kind
        if (!moving) {
            // With the animations off, a still ring for a moment instead of the light running round.
            val end = object : Runnable {
                override fun run() {
                    if (still !== this) return
                    still = null
                    view.invalidate()
                    onEnd?.invoke()
                }
            }
            still = end
            view.invalidate()
            view.postDelayed(end, Nihil.PULSE)
            return
        }
        val charge = kind == Glyph.Pulse.CHARGE
        val next = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (charge) RISE else SWEEP
            repeatCount = if (kind == Glyph.Pulse.SIGNAL) 1 else 0
            interpolator = if (charge) LinearInterpolator() else IN_OUT_CUBIC
            addUpdateListener {
                value = it.animatedValue as Float
                view.invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (animator !== animation) return
                    animator = null
                    view.invalidate()
                    onEnd?.invoke()
                }
            })
        }
        animator = next
        next.start()
    }

    fun cancel() {
        animator?.cancel()
        still?.let {
            view.removeCallbacks(it)
            it.run()
        }
    }

    fun draw(canvas: Canvas) {
        if ((animator == null && still == null) || perimeter <= 0f) return
        when {
            still != null -> drawStill(canvas)
            pulse == Glyph.Pulse.CHARGE -> drawRise(canvas)
            else -> drawSweep(canvas)
        }
    }

    private fun drawStill(canvas: Canvas) {
        val tint = if (pulse == Glyph.Pulse.SIGNAL) Nihil.SIGNAL else Nihil.INK
        for ((color, width) in listOf(withAlpha(tint, 0.22f) to 7 * density, tint to 2 * density)) {
            paint.color = color
            paint.strokeWidth = width
            canvas.drawPath(ring, paint)
        }
    }

    private fun drawSweep(canvas: Canvas) {
        val tint = if (pulse == Glyph.Pulse.SIGNAL) Nihil.SIGNAL else Nihil.INK
        val segment = max(perimeter * 0.0325f, 48 * density)
        val head = value * (perimeter + segment)
        val from = corner + max(0f, head - segment)
        val to = corner + min(perimeter, head)
        stroke(canvas, from, to, withAlpha(tint, 0.22f), 7 * density)
        stroke(canvas, from, to, tint, 2 * density)
    }

    private fun drawRise(canvas: Canvas) {
        val climb = EASE.getInterpolation((value / 0.7f).coerceAtMost(1f))
        val out = ((value - 0.7f) / 0.3f).coerceIn(0f, 1f)
        val fade = 1f - (1f - (1f - out).pow(3))
        val half = perimeter / 2
        val reach = climb * half
        if (reach <= 1f || fade <= 0f) return
        val long = half * 0.12f
        val short = max(half * 0.05f, 24 * density)
        for (side in SIDES) {
            beam(canvas, side, reach, reach, 0.14f * fade, 2 * density)
            beam(canvas, side, reach, long, 0.26f * fade, 2 * density)
            beam(canvas, side, reach, short, 0.22f * fade, 7 * density)
            beam(canvas, side, reach, short, fade, 2 * density)
        }
    }

    private fun beam(canvas: Canvas, side: Int, reach: Float, length: Float, alpha: Float, width: Float) {
        val tail = max(0f, reach - length)
        if (side < 0) stroke(canvas, tail, reach, withAlpha(Nihil.INK, alpha), width)
        else stroke(canvas, perimeter - reach, perimeter - tail, withAlpha(Nihil.INK, alpha), width)
    }

    private fun stroke(canvas: Canvas, from: Float, to: Float, color: Int, width: Float) {
        var length = min(to - from, perimeter)
        if (length <= 0.5f) return
        var at = ((from % perimeter) + perimeter) % perimeter
        paint.color = color
        paint.strokeWidth = width
        while (length > 0.5f) {
            val end = min(at + length, perimeter)
            piece.reset()
            measure.getSegment(at, end, piece, true)
            canvas.drawPath(piece, paint)
            length -= end - at
            at = 0f
        }
    }

    private companion object {
        val SIDES = intArrayOf(-1, 1)
        const val SWEEP = 1100L
        const val RISE = 1800L
        val IN_OUT_CUBIC = PathInterpolator(0.65f, 0f, 0.35f, 1f)
    }
}
