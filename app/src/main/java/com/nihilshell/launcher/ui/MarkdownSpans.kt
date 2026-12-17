package com.nihilshell.launcher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.style.BulletSpan
import android.text.style.ClickableSpan
import android.text.style.DynamicDrawableSpan
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.text.style.LeadingMarginSpan
import android.text.style.LineBackgroundSpan
import android.text.style.LineHeightSpan
import android.text.style.QuoteSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.Markdown
import com.nihilshell.launcher.core.Markdown.Block
import kotlin.math.roundToInt

/**
 * The desktop's Markdown drawn as a note draws it: [Markdown]'s blocks as the spans of a TextView's text at
 * [size] sp, in the desktop's greys. Only a task's mark and a link of the web are ever touched ([MarkdownView]).
 */
object MarkdownSpans {
    fun render(
        context: Context,
        blocks: List<Block>,
        size: Float,
        onTask: ((Int) -> Unit)? = null,
        onLink: ((String) -> Unit)? = null,
    ): CharSequence {
        val out = SpannableStringBuilder()
        val fonts = Nihil.fonts(context)
        val px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, context.resources.displayMetrics)

        // A span can be set once: each piece of a task's line has a mark of its own that ticks it.
        fun runs(runs: List<Markdown.Run>, task: (() -> Tick)? = null) {
            for (run in runs) {
                val start = out.length
                out.append(run.text)
                val end = out.length
                if (end == start) continue
                if (run.bold) out.span(StyleSpan(Typeface.BOLD), start, end)
                if (run.italic) out.span(StyleSpan(Typeface.ITALIC), start, end)
                if (run.struck) out.span(StrikethroughSpan(), start, end)
                if (run.code) {
                    out.span(TypefaceSpan(fonts.mono), start, end)
                    out.span(RelativeSizeSpan(Markdown.sized(size, Markdown.CODE_INLINE, Markdown.CODE_LEAST) / size), start, end)
                    out.span(ForegroundColorSpan(Nihil.CODE), start, end)
                }
                val link = run.link
                when {
                    link != null && onLink != null && Markdown.host(link).isNotEmpty() -> out.span(Link(link, onLink), start, end)
                    link != null -> Unit
                    task != null -> out.span(task(), start, end)
                }
            }
        }

        // What follows a paragraph, as the desktop's margins: after the last of them, nothing.
        fun spaced(start: Int, after: Int, last: Boolean) {
            if (!last && out.length > start) out.span(Spacing(context.dp(after)), start, out.length)
        }

        blocks.forEachIndexed { i, block ->
            val last = i == blocks.size - 1
            val start = out.length
            when (block) {
                is Block.Para -> runs(block.runs)
                is Block.Quote -> {
                    runs(block.runs)
                    out.span(ForegroundColorSpan(Nihil.DIM), start, out.length)
                }
                is Block.Title -> {
                    runs(block.runs)
                    val times = Markdown.TITLES[(block.level - 1).coerceIn(0, Markdown.TITLES.size - 1)]
                    out.span(StyleSpan(Typeface.BOLD), start, out.length)
                    out.span(RelativeSizeSpan(Markdown.sized(size, times, 0) / size), start, out.length)
                }
                is Block.Task -> {
                    val tick: (() -> Tick)? = onTask?.let { ticks -> { Tick(block.line, ticks) } }
                    // The mark's words are what TalkBack reads of it: To do, Done.
                    out.append(context.getString(if (block.done) R.string.tasks_done else R.string.tasks_todo))
                    val mark = LineIcon(if (block.done) LineIcon.Shape.TICKED else LineIcon.Shape.BOX, if (block.done) Nihil.INK else Nihil.DIM)
                    val side = (px * MARK).roundToInt()
                    mark.setBounds(0, 0, side, side)
                    out.span(ImageSpan(mark, DynamicDrawableSpan.ALIGN_CENTER), start, out.length)
                    out.append("\u00A0 ")
                    tick?.let { out.span(it(), start, out.length) }
                    runs(block.runs, tick)
                }
                is Block.Items -> {
                    val numbers = if (block.numbered) numberWidth(context, px, block.items.size) else 0
                    block.items.forEachIndexed { n, item ->
                        val from = out.length
                        runs(item)
                        if (n < block.items.size - 1) out.append("\n")
                        val marker: Any = if (block.numbered) Numbered(n + 1, numbers, Nihil.DIM) else BulletSpan(context.dp(10), Nihil.DIM, context.dp(2))
                        out.span(marker, from, out.length)
                        if (n < block.items.size - 1) out.span(Spacing(context.dp(ITEM)), from, out.length)
                    }
                }
                is Block.Code -> {
                    out.append(block.text.ifEmpty { " " })
                    out.span(TypefaceSpan(fonts.mono), start, out.length)
                    out.span(RelativeSizeSpan(Markdown.sized(size, Markdown.CODE_BLOCK, Markdown.CODE_LEAST) / size), start, out.length)
                    out.span(ForegroundColorSpan(Nihil.CODE), start, out.length)
                    out.span(LineBackgroundSpan.Standard(Nihil.SURFACE), start, out.length)
                    out.span(LeadingMarginSpan.Standard(context.dp(12)), start, out.length)
                }
            }
            if (!last) out.append("\n")
            if (block is Block.Quote) out.span(QuoteSpan(Nihil.DIM, context.dp(2), context.dp(10)), start, out.length)
            spaced(start, if (block is Block.Task) ITEM else BLOCK, last)
        }
        return out
    }

    private fun SpannableStringBuilder.span(what: Any, start: Int, end: Int) {
        if (end > start) setSpan(what, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    // As wide as the widest number of the list and its full stop, and a gap.
    private fun numberWidth(context: Context, px: Float, count: Int): Int {
        val paint = Paint().apply {
            textSize = px
            typeface = Nihil.fonts(context).sans
        }
        return (paint.measureText("$count.") + context.dp(8f)).roundToInt()
    }

    private const val BLOCK = 10
    private const val ITEM = 4
    private const val MARK = 1.2f

    /** A task's mark, and its words where they aren't a link: a touch ticks it, or unticks it. */
    class Tick(val line: Int, private val onTick: (Int) -> Unit) : ClickableSpan() {
        override fun onClick(widget: View) = onTick(line)

        override fun updateDrawState(ds: TextPaint) = Unit
    }

    /** A link of the web, in ink and underlined, as the desktop's. */
    class Link(val url: String, private val onOpen: (String) -> Unit) : ClickableSpan() {
        override fun onClick(widget: View) = onOpen(url)

        override fun updateDrawState(ds: TextPaint) {
            ds.color = Nihil.INK
            ds.isUnderlineText = true
        }
    }

    // Room under the last line of a paragraph, as the desktop's margin under it.
    private class Spacing(private val after: Int) : LineHeightSpan {
        override fun chooseHeight(text: CharSequence, start: Int, end: Int, spanstartv: Int, lineHeight: Int, fm: Paint.FontMetricsInt) {
            if (end != (text as? Spanned)?.getSpanEnd(this)) return
            fm.descent += after
            fm.bottom += after
        }
    }

    // A numbered item: its number in the margin of its first line.
    private class Numbered(private val n: Int, private val width: Int, private val color: Int) : LeadingMarginSpan {
        override fun getLeadingMargin(first: Boolean): Int = width

        override fun drawLeadingMargin(
            c: Canvas,
            p: Paint,
            x: Int,
            dir: Int,
            top: Int,
            baseline: Int,
            bottom: Int,
            text: CharSequence,
            start: Int,
            end: Int,
            first: Boolean,
            layout: Layout?,
        ) {
            if (!first || (text as? Spanned)?.getSpanStart(this) != start) return
            val was = p.color
            p.color = color
            c.drawText("$n.", x.toFloat() + if (dir < 0) -width else 0, baseline.toFloat(), p)
            p.color = was
        }
    }
}

/**
 * Text that [MarkdownSpans] drew: a touch on a task's mark or a link does what it does, and any other is
 * left to what it's in, to scroll it, lift it or slide the page. [live] false, none is.
 */
class MarkdownView(context: Context) : TextView(context) {
    var live = true
        set(value) {
            field = value
            if (!value) pressed = null
        }
    private var pressed: ClickableSpan? = null

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!live) return false
        val span = spanAt(event.x, event.y)
        return when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressed = span
                span != null
            }
            MotionEvent.ACTION_MOVE -> pressed != null
            MotionEvent.ACTION_UP -> {
                val was = pressed
                pressed = null
                if (was != null && was === span) was.onClick(this)
                was != null
            }
            else -> {
                pressed = null
                false
            }
        }
    }

    private fun spanAt(x: Float, y: Float): ClickableSpan? {
        val layout = layout ?: return null
        val spanned = text as? Spanned ?: return null
        val lx = x - totalPaddingLeft + scrollX
        val ly = y - totalPaddingTop + scrollY
        if (ly < 0 || ly >= layout.height) return null
        val line = layout.getLineForVertical(ly.toInt())
        if (lx < layout.getLineLeft(line) || lx > layout.getLineRight(line)) return null
        val at = layout.getOffsetForHorizontal(line, lx)
        val spans = spanned.getSpans(at, at, ClickableSpan::class.java)
        return spans.firstOrNull { it is MarkdownSpans.Link } ?: spans.firstOrNull()
    }
}
