package com.nihilshell.launcher.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.nihilshell.launcher.core.Keys

val EASE = PathInterpolator(0.2f, 0f, 0f, 1f)
val OUT_CUBIC = PathInterpolator(0.33f, 1f, 0.68f, 1f)
val IN_CUBIC = PathInterpolator(0.32f, 0f, 0.67f, 0f)
val IN_OUT_SINE = PathInterpolator(0.37f, 0f, 0.63f, 1f)

fun Context.text(
    value: CharSequence = "",
    size: Float = Nihil.Text.LARGE,
    color: Int = Nihil.INK,
    face: Typeface = Nihil.fonts(this).sans,
    spacing: Float = 0f,
): TextView = Words(this).apply {
    text = value
    typeface = face
    setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
    setTextColor(color)
    letterSpacing = spacing
    includeFontPadding = false
}

fun Context.mono(value: CharSequence = "", size: Float = Nihil.Text.LABEL, color: Int = Nihil.MUTED): TextView =
    text(value, size, color, Nihil.fonts(this).mono)

/** NIHIL's text: what comes from elsewhere (an app's name, a task, a song) has its emoji at the height of its words. */
class Words(context: Context) : TextView(context) {
    override fun setText(text: CharSequence?, type: BufferType?) {
        super.setText(text?.let(Emoji::fit), type)
    }
}

fun rounded(color: Int, radius: Float, strokeWidth: Int = 0, strokeColor: Int = 0): GradientDrawable =
    GlassDrawable().apply {
        setColor(color)
        cornerRadius = radius
        if (strokeWidth > 0) setStroke(strokeWidth, strokeColor)
    }

fun ripple(radius: Float, content: Drawable? = null): RippleDrawable =
    RippleDrawable(
        ColorStateList.valueOf(withAlpha(Nihil.INK, 0.11f)),
        LayerDrawable(arrayOf(content ?: ColorDrawable(0), focused(radius))),
        GradientDrawable().apply {
            setColor(Nihil.INK)
            cornerRadius = radius
        },
    )

/** Where the keyboard is: a 2 dp ring of ink with void inside it, seen on ink as on black. Only while focused. */
fun focused(radius: Float): Drawable = StateListDrawable().apply {
    addState(intArrayOf(android.R.attr.state_focused), ring(radius))
}

private fun ring(radius: Float): Drawable {
    val line = (2 * android.content.res.Resources.getSystem().displayMetrics.density + 0.5f).toInt()
    fun stroke(color: Int, r: Float) = GradientDrawable().apply {
        cornerRadius = r
        setStroke(line, color)
    }
    return LayerDrawable(arrayOf(stroke(Nihil.INK, radius), stroke(Nihil.VOID, (radius - line).coerceAtLeast(0f)))).apply {
        setLayerInset(1, line, line, line, line)
    }
}

/** What TalkBack calls a view (a button, a switch), and whether it is on when it can be. */
fun View.role(name: String, checked: (() -> Boolean)? = null) {
    accessibilityDelegate = object : View.AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            info.className = name
            if (checked != null) {
                info.isCheckable = true
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.BAKLAVA) {
                    info.checked = if (checked()) AccessibilityNodeInfo.CHECKED_STATE_TRUE else AccessibilityNodeInfo.CHECKED_STATE_FALSE
                } else {
                    @Suppress("DEPRECATION")
                    info.isChecked = checked()
                }
                info.isSelected = false
            }
        }
    }
}

val BUTTON: String = android.widget.Button::class.java.name
val SWITCH: String = android.widget.Switch::class.java.name

/** A drag picked up: Android 14's own feel for it, before it the long press's. */
val DRAG_START: Int
    get() = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        android.view.HapticFeedbackConstants.DRAG_START
    } else {
        android.view.HapticFeedbackConstants.LONG_PRESS
    }

/** With the animations off (the duration scale at 0), what moves is drawn still. */
val moving: Boolean get() = ValueAnimator.areAnimatorsEnabled()

/** [ms], or longer when Time to take action asks for it. */
fun Context.timeout(ms: Long, controls: Boolean = false): Long {
    val manager = getSystemService(AccessibilityManager::class.java) ?: return ms
    val flags = AccessibilityManager.FLAG_CONTENT_TEXT or (if (controls) AccessibilityManager.FLAG_CONTENT_CONTROLS else 0)
    return manager.getRecommendedTimeoutMillis(ms.toInt(), flags).toLong()
}

/** Esc does what Back does: [back] once, however long it is held. */
fun escape(event: KeyEvent, back: () -> Unit): Boolean {
    if (!Keys.escape(event.keyCode, event.isCtrlPressed || event.isMetaPressed)) return false
    if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) back()
    return true
}

fun View.pad(all: Int) = setPadding(all, all, all, all)

/** The same text again lays nothing out again. */
fun TextView.renew(value: CharSequence) {
    if (!android.text.TextUtils.equals(text, value)) text = value
}

fun lp(width: Int, height: Int, gravity: Int = Gravity.NO_GRAVITY) = FrameLayout.LayoutParams(width, height, gravity)

fun llp(width: Int, height: Int, weight: Float = 0f) = LinearLayout.LayoutParams(width, height, weight)

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

// Drawn as the desktop's, 36 high, in 48 to the touch, and taller with its text when that takes two lines: the ring
// always keeps 6 dp around the words. Armed, a second tap does it: ringed in red then, never at rest.
class KeyButton(context: Context, label: CharSequence, private val accent: Boolean = false) : TextView(context) {
    private val ready = true
    private val radius = context.dp(Nihil.Radius.CONTROL)
    private val inset = context.dp((Nihil.TOUCH - 36) / 2)

    var armed = false
        set(value) {
            field = value
            paint()
        }

    init {
        text = label
        typeface = Nihil.fonts(context).mono
        setTextSize(TypedValue.COMPLEX_UNIT_SP, Nihil.Text.LABEL)
        includeFontPadding = false
        gravity = Gravity.CENTER
        minHeight = context.dp(Nihil.TOUCH)
        minWidth = context.dp(Nihil.TOUCH)
        setPadding(context.dp(14), inset + context.dp(6), context.dp(14), inset + context.dp(6))
        isClickable = true
        isFocusable = true
        paint()
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        if (ready) paint()
    }

    override fun getAccessibilityClassName(): CharSequence = BUTTON

    private fun paint() {
        val (fill, edge, ink) = when {
            !isEnabled -> Triple(Nihil.SURFACE, Nihil.LINE, Nihil.FAINT)
            armed -> Triple(Nihil.SURFACE, Nihil.SIGNAL, Nihil.INK)
            accent -> Triple(Nihil.INK, Nihil.INK, Nihil.VOID)
            else -> Triple(Nihil.SURFACE, Nihil.LINE, Nihil.DIM)
        }
        setTextColor(ink)
        background = InsetDrawable(ripple(radius, rounded(fill, radius, context.dp(1), edge)), 0, inset, 0, inset)
    }
}

class Toggle(context: Context) : View(context) {
    private val track = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var position = 0f
    private var animator: ValueAnimator? = null
    private var row: View? = null

    var onChange: ((Boolean) -> Unit)? = null

    var checked = false
        private set

    init {
        isClickable = true
        isFocusable = true
        setOnClickListener { set(!checked, animate = true, notify = true) }
        role(SWITCH) { checked }
    }

    /** The [row] it sits in speaks for it: one stop, a switch with the row's title, saying when it changes. */
    fun speaksThrough(row: View) {
        this.row = row
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        row.role(SWITCH) { checked }
        row.stateDescription = state()
    }

    private fun state(): String = context.getString(if (checked) com.nihilshell.launcher.R.string.state_on else com.nihilshell.launcher.R.string.state_off)

    fun set(value: Boolean, animate: Boolean = false, notify: Boolean = false) {
        if (value == checked && animator == null) {
            position = if (value) 1f else 0f
            invalidate()
            return
        }
        checked = value
        row?.stateDescription = state()
        animator?.cancel()
        val target = if (value) 1f else 0f
        if (!animate) {
            position = target
            invalidate()
        } else {
            animator = ValueAnimator.ofFloat(position, target).apply {
                duration = Nihil.FAST
                interpolator = EASE
                addUpdateListener {
                    position = it.animatedValue as Float
                    invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (animator === animation) animator = null
                    }
                })
                start()
            }
        }
        if (notify) onChange?.invoke(value)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        setMeasuredDimension(context.dp(40), context.dp(24))

    override fun onDraw(canvas: Canvas) {
        val edge = context.dp(1f)
        rect.set(edge / 2, edge / 2, width - edge / 2, height - edge / 2)
        val r = rect.height() / 2
        track.style = Paint.Style.FILL
        track.color = withAlpha(Nihil.INK, position)
        canvas.drawRoundRect(rect, r, r, track)
        track.style = Paint.Style.STROKE
        track.strokeWidth = edge
        track.color = blend(Nihil.OFF, Nihil.INK, position)
        canvas.drawRoundRect(rect, r, r, track)
        val dotR = context.dp(7f)
        val inset = context.dp(5f) + dotR
        val cx = inset + (width - 2 * inset) * position
        dot.color = blend(Nihil.MUTED, Nihil.VOID, position)
        canvas.drawCircle(cx, height / 2f, dotR, dot)
    }
}

/** Options side by side, 20 apart; those that don't fit on the line go on to the next, as words do. */
class Choice(
    context: Context,
    options: List<String>,
    selected: Int,
    private val onSelect: (Int) -> Unit,
) : ViewGroup(context) {
    private val items = ArrayList<TextView>()
    private val gap = context.dp(20)

    var selected = selected
        private set

    init {
        options.forEachIndexed { index, label ->
            val item = context.text(label, Nihil.Text.BODY, Nihil.MUTED).apply {
                gravity = Gravity.CENTER
                minHeight = context.dp(Nihil.TOUCH)
                foreground = focused(context.dp(Nihil.Radius.SMALL))
                setOnClickListener { select(index, notify = true) }
                role(android.widget.RadioButton::class.java.name) { this@Choice.selected == index }
            }
            items += item
            addView(item)
        }
        select(selected, notify = false)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val room = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) Int.MAX_VALUE
        else MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        val each = if (room == Int.MAX_VALUE) MeasureSpec.UNSPECIFIED else MeasureSpec.AT_MOST
        var x = 0
        var top = 0
        var line = 0
        var widest = 0
        for (item in items) {
            item.measure(MeasureSpec.makeMeasureSpec(if (room == Int.MAX_VALUE) 0 else room, each), MeasureSpec.UNSPECIFIED)
            if (x > 0 && x + gap + item.measuredWidth > room) {
                top += line
                x = 0
                line = 0
            }
            if (x > 0) x += gap
            x += item.measuredWidth
            line = maxOf(line, item.measuredHeight)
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
        for (item in items) {
            val w = item.measuredWidth
            if (x > 0 && x + gap + w > room) {
                top += line
                x = 0
                line = 0
            }
            if (x > 0) x += gap
            val left = if (rtl) r - l - paddingRight - x - w else paddingLeft + x
            item.layout(left, top, left + w, top + item.measuredHeight)
            x += w
            line = maxOf(line, item.measuredHeight)
        }
    }

    fun select(index: Int, notify: Boolean) {
        selected = index
        paint()
        if (notify) onSelect(index)
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        items.forEach { it.isEnabled = enabled }
        paint()
    }

    private fun paint() {
        items.forEachIndexed { i, item ->
            val on = i == selected
            item.setTextColor(if (!isEnabled) Nihil.FAINT else if (on) Nihil.INK else Nihil.MUTED)
            item.isSelected = on
            // Drawn 36 high, as on the desktop, in 48 to the touch.
            item.background = if (on) InsetDrawable(Underline(context.dp(2f), if (isEnabled) Nihil.INK else Nihil.OFF), 0, 0, 0, context.dp(6)) else null
        }
    }

    private class Underline(private val thickness: Float, color: Int) : Drawable() {
        private val paint = Paint().apply { this.color = color }
        override fun draw(canvas: Canvas) {
            val b = bounds
            canvas.drawRect(b.left.toFloat(), b.bottom - thickness, b.right.toFloat(), b.bottom.toFloat(), paint)
        }
        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) = Unit
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
    }
}

/**
 * A line with its last child at the far end, as the clock card's battery and alarm; when the line is too narrow
 * for all of them, the last goes under the rest, at the start, and the rest share the line.
 */
class EndRow(context: Context) : ViewGroup(context) {
    private val gap = context.dp(10)
    private val under = context.dp(6)
    private var split = false

    private fun shown(): List<View> = (0 until childCount).map(::getChildAt).filter { it.visibility != View.GONE }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val unbounded = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED
        val room = if (unbounded) Int.MAX_VALUE / 2 else MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        val views = shown()
        val free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        views.forEach { it.measure(free, free) }
        split = views.size > 1 && views.sumOf { it.measuredWidth } + gap * (views.size - 1) > room
        var height: Int
        var width: Int
        if (!split) {
            height = views.maxOfOrNull { it.measuredHeight } ?: 0
            width = views.sumOf { it.measuredWidth } + gap * (views.size - 1).coerceAtLeast(0)
        } else {
            var left = room
            var line = 0
            for (view in views.dropLast(1)) {
                view.measure(MeasureSpec.makeMeasureSpec(left.coerceAtLeast(0), MeasureSpec.AT_MOST), free)
                left -= view.measuredWidth + gap
                line = maxOf(line, view.measuredHeight)
            }
            val last = views.last()
            last.measure(MeasureSpec.makeMeasureSpec(room, MeasureSpec.AT_MOST), free)
            height = line + under + last.measuredHeight
            width = room
        }
        setMeasuredDimension(
            resolveSize(width + paddingLeft + paddingRight, widthMeasureSpec),
            resolveSize(height + paddingTop + paddingBottom, heightMeasureSpec),
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val views = shown()
        if (views.isEmpty()) return
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        val inner = r - l - paddingLeft - paddingRight
        fun place(view: View, x: Int, top: Int, line: Int) {
            val left = if (rtl) r - l - paddingRight - x - view.measuredWidth else paddingLeft + x
            val y = top + (line - view.measuredHeight) / 2
            view.layout(left, y, left + view.measuredWidth, y + view.measuredHeight)
        }
        val first = views.dropLast(1)
        val line = (if (split) first else views).maxOfOrNull { it.measuredHeight } ?: 0
        var x = 0
        for (view in first) {
            place(view, x, paddingTop, line)
            x += view.measuredWidth + gap
        }
        val last = views.last()
        if (split) place(last, 0, paddingTop + line + under, last.measuredHeight)
        else place(last, inner - last.measuredWidth, paddingTop, line)
    }
}

class Notice(context: Context) : LinearLayout(context) {
    private val message = context.text("", Nihil.Text.BODY, Nihil.INK)
    private val hide = Runnable { animate().alpha(0f).translationY(context.dp(8f)).setDuration(Nihil.NORMAL).setInterpolator(EASE).start() }

    init {
        orientation = VERTICAL
        setPadding(context.dp(Nihil.Space.ROW_PADDING), context.dp(Nihil.Space.FIELD_PADDING), context.dp(Nihil.Space.ROW_PADDING), context.dp(Nihil.Space.FIELD_PADDING))
        background = rounded(Nihil.VOID, context.dp(Nihil.Radius.CARD), context.dp(1), Nihil.LINE)
        addView(context.mono(context.getString(com.nihilshell.launcher.R.string.app_name)))
        addView(message, llp(WRAP, WRAP).apply { topMargin = context.dp(6) })
        alpha = 0f
        isClickable = false
    }

    fun show(text: CharSequence, wrong: Boolean = false, hold: Long = 2200) {
        message.text = text
        message.setCompoundDrawablesRelative(if (wrong) Led(context, Nihil.SIGNAL) else null, null, null, null)
        message.compoundDrawablePadding = context.dp(8)
        removeCallbacks(hide)
        translationY = context.dp(8f)
        animate().alpha(1f).translationY(0f).setDuration(Nihil.FAST).setInterpolator(EASE).start()
        @Suppress("DEPRECATION")
        announceForAccessibility(text)
        postDelayed(hide, context.timeout(hold))
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean = false
}

/** A 6 dp light: red before what went wrong, ink pulsing before what is under way. */
class Led(context: Context, color: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private val size = context.dp(6)

    init {
        setBounds(0, 0, size, size)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), b.width() / 2f, paint)
    }

    override fun getIntrinsicWidth() = size
    override fun getIntrinsicHeight() = size
    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
}

/**
 * A line of state, as the desktop's Alert: a note in its own grey; what is under way after a light
 * that pulses; what went wrong in ink, Space Grotesk at 13, after a red LED.
 */
class Status(
    context: Context,
    private val size: Float = Nihil.Text.LABEL,
    private val color: Int = Nihil.MUTED,
    private val face: Typeface = Nihil.fonts(context).mono,
) : TextView(context) {
    private val led = Led(context, Nihil.SIGNAL)
    private val light = Led(context, Nihil.INK)
    private val pulse = ValueAnimator.ofFloat(1f, 0.2f).apply {
        duration = Nihil.PULSE
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
        interpolator = IN_OUT_SINE
        addUpdateListener { light.alpha = ((it.animatedValue as Float) * 255).toInt() }
    }
    private var busy = false

    init {
        includeFontPadding = false
        compoundDrawablePadding = context.dp(8)
        note("")
    }

    fun note(text: CharSequence) = show(text, wrong = false, working = false)

    fun busy(text: CharSequence) = show(text, wrong = false, working = true)

    fun wrong(text: CharSequence) = show(text, wrong = true, working = false)

    private fun show(text: CharSequence, wrong: Boolean, working: Boolean) {
        this.text = Emoji.fit(text)
        typeface = if (wrong) Nihil.fonts(context).sans else face
        setTextSize(TypedValue.COMPLEX_UNIT_SP, if (wrong) Nihil.Text.SMALL else size)
        setTextColor(if (wrong) Nihil.INK else color)
        setCompoundDrawablesRelative(if (wrong) led else if (working) light else null, null, null, null)
        busy = working
        if (busy && isAttachedToWindow) glow() else pulse.cancel()
    }

    // With the animations off the light stays lit instead of pulsing.
    private fun glow() {
        if (!moving) {
            pulse.cancel()
            light.alpha = 255
        } else if (!pulse.isStarted) {
            pulse.start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (busy) glow()
    }

    override fun onDetachedFromWindow() {
        pulse.cancel()
        super.onDetachedFromWindow()
    }
}

/** What can't be undone: the first tap arms it, a second within three seconds does it. */
class Arming(private val view: View, private val shown: (Boolean) -> Unit) {
    private val disarm = Runnable { set(false) }

    var armed = false
        private set

    fun tap(action: () -> Unit) {
        if (armed) {
            set(false)
            action()
        } else {
            set(true)
            view.postDelayed(disarm, view.context.timeout(Nihil.DISARM, controls = true))
        }
    }

    fun set(value: Boolean) {
        view.removeCallbacks(disarm)
        if (armed == value) return
        armed = value
        shown(value)
    }
}

/** "Again to delete": the label of an armed action, sentence case kept. */
fun Context.againTo(label: CharSequence): String =
    getString(com.nihilshell.launcher.R.string.confirm_to, label.toString().replaceFirstChar { it.lowercase(resources.configuration.locales[0]) })

fun Context.rule(): View = View(this).apply { background = ColorDrawable(Nihil.LINE) }

fun Context.keycap(key: String): TextView = mono(key, Nihil.Text.LABEL, Nihil.DIM).apply {
    gravity = Gravity.CENTER
    minWidth = dp(20)
    minHeight = dp(20)
    setPadding(dp(Nihil.Space.GRID_GAP), 0, dp(Nihil.Space.GRID_GAP), 0)
    background = rounded(Nihil.SURFACE, dp(Nihil.Radius.SMALL), dp(1), Nihil.LINE)
}

/**
 * A frame told its size before what is in it is measured, so that [fit] can lay that out for the room
 * there is: in pixels, the height -1 where the frame takes what it is given, and then at most [most]
 * of what it is given, if [most] is set.
 */
class Fitted(context: Context, private val fit: (width: Int, height: Int) -> Unit, private val most: Float = 0f) : FrameLayout(context) {
    private var fitW = -1
    private var fitH = -1

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val mode = MeasureSpec.getMode(heightMeasureSpec)
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = if (mode == MeasureSpec.EXACTLY) MeasureSpec.getSize(heightMeasureSpec) else -1
        if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY && (w != fitW || h != fitH)) {
            fitW = w
            fitH = h
            fit(w, h)
        }
        val height = if (most > 0f && mode == MeasureSpec.AT_MOST) {
            MeasureSpec.makeMeasureSpec((MeasureSpec.getSize(heightMeasureSpec) * most).toInt(), MeasureSpec.AT_MOST)
        } else {
            heightMeasureSpec
        }
        super.onMeasure(widthMeasureSpec, height)
    }
}

/** LEDs off, as the desktop's dot screen with no picture: dots of off [pitch] apart, from one tile. */
class UnlitDots(context: Context, pitch: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shift = android.graphics.Matrix()

    init {
        val tile = android.graphics.Bitmap.createBitmap(pitch, pitch, android.graphics.Bitmap.Config.ARGB_8888)
        Canvas(tile).drawCircle(pitch / 2f, pitch / 2f, context.dp(1.5f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Nihil.OFF })
        paint.shader = android.graphics.BitmapShader(tile, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT)
    }

    override fun draw(canvas: Canvas) {
        shift.setTranslate(bounds.left.toFloat(), bounds.top.toFloat())
        paint.shader.setLocalMatrix(shift)
        canvas.drawRect(bounds, paint)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
}

fun blend(from: Int, to: Int, t: Float): Int {
    val k = t.coerceIn(0f, 1f)
    fun ch(shift: Int) = (((from shr shift) and 0xFF) + (((to shr shift) and 0xFF) - ((from shr shift) and 0xFF)) * k).toInt()
    return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

fun withAlpha(color: Int, alpha: Float): Int =
    ((alpha.coerceIn(0f, 1f) * 255).toInt() shl 24) or (color and 0x00FFFFFF)
