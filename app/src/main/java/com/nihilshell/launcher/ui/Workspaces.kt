package com.nihilshell.launcher.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.os.Bundle
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import kotlin.math.abs
import kotlin.math.roundToInt

class Workspaces(context: Context) : ViewGroup(context) {
    var onPage: ((Int) -> Unit)? = null

    var page = 0
        private set

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val fling = ViewConfiguration.get(context).scaledMinimumFlingVelocity * 4
    private var downX = 0f
    private var downY = 0f
    private var startScroll = 0
    private var dragging = false
    private var velocity: VelocityTracker? = null
    private var animator: ValueAnimator? = null

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        val exact = { size: Int -> MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY) }
        for (i in 0 until childCount) getChildAt(i).measure(exact(w), exact(h))
        setMeasuredDimension(w, h)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l
        page = page.coerceIn(0, (childCount - 1).coerceAtLeast(0))
        for (i in 0 until childCount) getChildAt(i).layout(i * w, 0, (i + 1) * w, b - t)
        if (animator == null && !dragging) scrollTo(page * w, 0)
    }

    fun show(index: Int, animate: Boolean = true) {
        val target = index.coerceIn(0, (childCount - 1).coerceAtLeast(0))
        val changed = target != page
        page = target
        animator?.cancel()
        val to = target * width
        if (!animate || width == 0) {
            scrollTo(to, 0)
        } else {
            animator = ValueAnimator.ofInt(scrollX, to).apply {
                duration = Nihil.NORMAL
                interpolator = EASE
                addUpdateListener { scrollTo(it.animatedValue as Int, 0) }
                start()
            }
        }
        if (changed) onPage?.invoke(target)
    }

    fun beginDrag() {
        animator?.cancel()
        animator = null
        startScroll = scrollX
    }

    fun dragTo(dx: Float) {
        val max = (childCount - 1).coerceAtLeast(0) * width
        scrollTo((startScroll - dx).roundToInt().coerceIn(0, max), 0)
    }

    fun endDrag(velocityX: Float) {
        val nearest = if (width > 0) (scrollX.toFloat() / width).roundToInt() else page
        show(
            when {
                velocityX < -fling -> page + 1
                velocityX > fling -> page - 1
                else -> nearest
            },
        )
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                dragging = false
                track(ev, reset = true)
            }
            MotionEvent.ACTION_MOVE -> {
                track(ev)
                if (!dragging) begin(ev)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging = false
        }
        return dragging
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        track(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging) begin(ev)
                if (dragging) {
                    val max = (childCount - 1) * width
                    scrollTo((startScroll - (ev.x - downX)).roundToInt().coerceIn(0, max), 0)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    val tracker = velocity
                    tracker?.computeCurrentVelocity(1000)
                    val vx = tracker?.xVelocity ?: 0f
                    val nearest = if (width > 0) (scrollX.toFloat() / width).roundToInt() else page
                    show(
                        when {
                            vx < -fling -> page + 1
                            vx > fling -> page - 1
                            else -> nearest
                        },
                    )
                }
                dragging = false
                velocity?.recycle()
                velocity = null
            }
        }
        return true
    }

    private fun begin(ev: MotionEvent) {
        // One page: nothing to slide to, and the swipe is left to what's under it.
        if (childCount < 2) return
        val dx = ev.x - downX
        val dy = ev.y - downY
        if (abs(dx) > slop && abs(dx) > abs(dy)) {
            dragging = true
            animator?.cancel()
            animator = null
            startScroll = scrollX
            downX = ev.x
            parent?.requestDisallowInterceptTouchEvent(true)
        }
    }

    private fun track(ev: MotionEvent, reset: Boolean = false) {
        if (reset) {
            velocity?.recycle()
            velocity = null
        }
        val tracker = velocity ?: VelocityTracker.obtain().also { velocity = it }
        tracker.addMovement(ev)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        scrollTo(page * w, 0)
    }

    // TalkBack and Switch Access go from page to page as the swipe does.
    override fun getAccessibilityClassName(): CharSequence = android.widget.HorizontalScrollView::class.java.name

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.isScrollable = childCount > 1
        if (page > 0) {
            info.addAction(AccessibilityAction.ACTION_SCROLL_BACKWARD)
            info.addAction(AccessibilityAction.ACTION_PAGE_LEFT)
        }
        if (page < childCount - 1) {
            info.addAction(AccessibilityAction.ACTION_SCROLL_FORWARD)
            info.addAction(AccessibilityAction.ACTION_PAGE_RIGHT)
        }
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val to = when (action) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, android.R.id.accessibilityActionPageRight -> page + 1
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, android.R.id.accessibilityActionPageLeft -> page - 1
            else -> return super.performAccessibilityAction(action, arguments)
        }
        if (to !in 0 until childCount) return false
        show(to, moving)
        return true
    }
}

/**
 * The pages as the desktop's workspaces: a dot of 6 for each, the one shown drawn out to 24 in ink, in
 * a column on the rail or in a row. Each is 48 to the touch.
 */
class PageDots(context: Context, names: List<String>, vertical: Boolean, private val onPick: (Int) -> Unit) : android.widget.LinearLayout(context) {
    private val dots = ArrayList<View>()
    private val pills = ArrayList<Pill>()

    init {
        orientation = if (vertical) VERTICAL else HORIZONTAL
        gravity = android.view.Gravity.CENTER
        names.forEachIndexed { index, name ->
            val pill = Pill(context, vertical)
            val dot = View(context).apply {
                contentDescription = name
                background = pill
                foreground = InsetDrawable(focused(context.dp(14f)), context.dp(10))
                setOnClickListener { onPick(index) }
            }
            pills += pill
            dots += dot
            addView(dot, llp(context.dp(Nihil.TOUCH), context.dp(Nihil.TOUCH)))
        }
        select(0)
    }

    fun select(index: Int) {
        val animate = isAttachedToWindow && moving
        dots.forEachIndexed { i, dot ->
            pills[i].shown(i == index, animate)
            dot.isSelected = i == index
        }
    }

    /** The last dot drawn hollow: a page not made yet, there while something waits to be dropped on it. */
    fun hollow(last: Boolean) {
        pills.forEachIndexed { i, pill -> pill.hollow = last && i == pills.size - 1 }
    }

    private class Pill(context: Context, private val vertical: Boolean) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val dot = context.dp(6f)
        private val ring = context.dp(1f)

        var hollow = false
            set(value) {
                if (field == value) return
                field = value
                invalidateSelf()
            }
        private val long = context.dp(24f)
        private var drawn = 0f
        private var animator: ValueAnimator? = null

        fun shown(on: Boolean, animate: Boolean) {
            val target = if (on) 1f else 0f
            if (drawn == target && animator == null) return
            animator?.cancel()
            animator = null
            if (!animate) {
                drawn = target
                invalidateSelf()
                return
            }
            animator = ValueAnimator.ofFloat(drawn, target).apply {
                duration = Nihil.NORMAL
                interpolator = EASE
                addUpdateListener {
                    drawn = it.animatedValue as Float
                    invalidateSelf()
                }
                start()
            }
        }

        override fun draw(canvas: Canvas) {
            val along = dot + (long - dot) * drawn
            val w = if (vertical) dot else along
            val h = if (vertical) along else dot
            val x = bounds.exactCenterX()
            val y = bounds.exactCenterY()
            paint.color = blend(if (hollow) Nihil.DIM else Nihil.OFF, Nihil.INK, drawn)
            paint.style = if (hollow) Paint.Style.STROKE else Paint.Style.FILL
            paint.strokeWidth = ring
            val inset = if (hollow) ring / 2 else 0f
            canvas.drawRoundRect(x - w / 2 + inset, y - h / 2 + inset, x + w / 2 - inset, y + h / 2 - inset, dot / 2, dot / 2, paint)
        }

        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: ColorFilter?) = Unit
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}

class SwipeBar(context: Context, private val pages: () -> Workspaces?) : android.widget.LinearLayout(context) {
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var tracker: VelocityTracker? = null

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        follow(ev)
        return dragging
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        follow(ev)
        return true
    }

    private fun follow(ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.rawX
                downY = ev.rawY
                dragging = false
                tracker?.recycle()
                tracker = VelocityTracker.obtain().also { it.addMovement(ev) }
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(ev)
                val dx = ev.rawX - downX
                if (!dragging && abs(dx) > slop && abs(dx) > abs(ev.rawY - downY)) {
                    dragging = true
                    downX = ev.rawX
                    pages()?.beginDrag()
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                if (dragging) pages()?.dragTo(ev.rawX - downX)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    tracker?.computeCurrentVelocity(1000)
                    pages()?.endDrag(tracker?.xVelocity ?: 0f)
                }
                dragging = false
                tracker?.recycle()
                tracker = null
            }
        }
    }
}
