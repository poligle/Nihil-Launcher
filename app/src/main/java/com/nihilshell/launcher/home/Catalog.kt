package com.nihilshell.launcher.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextUtils
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.Home
import com.nihilshell.launcher.ui.BUTTON
import com.nihilshell.launcher.ui.LineIcon
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.Sheet
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.mono
import com.nihilshell.launcher.ui.ripple
import com.nihilshell.launcher.ui.role
import com.nihilshell.launcher.ui.text
import kotlin.math.min

/**
 * What can be put on the home, as the sheet that + opens shows it: NIHIL's own first, each drawn small as it
 * comes, and under them sections of others (Android's, by app). One that there can be only one of and is on
 * already shows in grey and leads to its page; the rest go where the page in sight has room, or on a new page
 * at the end ([Arrange.add]).
 */
object Catalog {
    /** How one of NIHIL's looks, drawn in the dp of the widget itself, [w] × [h], on its card. */
    fun interface Sketch {
        fun draw(canvas: Canvas, w: Float, h: Float, paint: Paint, context: Context)
    }

    /**
     * One of NIHIL's, in the order the sheet shows them: its [icon] where there's no [sketch], on a card as its
     * widget has one ([card]), [tall] dp high for one whose height follows what's in it.
     */
    class Offer(val kind: String, val icon: LineIcon.Shape, val sketch: Sketch? = null, val card: Boolean = true, val tall: Int = 160)

    val NIHIL = listOf(
        Offer("clock", LineIcon.Shape.ALARM, Sketches.CLOCK, tall = 196),
        Offer("apps", LineIcon.Shape.HOME, Sketches.APPS, card = false),
        Offer("note", LineIcon.Shape.NOTE, Sketches.NOTE),
        Offer("media", LineIcon.Shape.PLAY, Sketches.MEDIA, tall = 182),
        Offer("photo", LineIcon.Shape.IMAGE, Sketches.PHOTO),
        Offer("system", LineIcon.Shape.BATTERY, Sketches.SYSTEM, tall = 132),
        Offer("tasks", LineIcon.Shape.TASKS, Sketches.TASKS, tall = 224),
        Offer("deck", LineIcon.Shape.LAPTOP, Sketches.DECK, tall = 226),
        Offer("calendar", LineIcon.Shape.ALARM, Sketches.CALENDAR, tall = 376),
        Offer("usage", LineIcon.Shape.DATA, Sketches.USAGE, tall = 162),
    )

    /** One choice in the sheet: its [preview], its [label], grey when it's [on] already; [pick] when it's chosen. */
    class Tile(val label: String, val preview: View, val on: Boolean, val said: String = label, val pick: () -> Unit)

    /** NIHIL's own as [now] has them: [pick] gets the kind chosen. */
    fun nihil(context: Context, now: Home.State, pick: (String) -> Unit): List<Tile> = NIHIL.map { offer ->
        val on = offer.kind !in Home.SEVERAL && offer.kind in now.on
        val label = Kinds.label(context, offer.kind)
        val said = if (on) context.getString(R.string.home_on_page, label, (now.page[offer.kind] ?: 0) + 1) else label
        Tile(label, Preview(context, offer), on, said) { pick(offer.kind) }
    }

    /** The sheet: [section] by [section], then [show]. */
    class Shelf(private val context: Context) {
        private val sheet = Sheet(context, context.getString(R.string.home_widgets))
        private val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        /** Its tiles two by two, under [title] if it has one. */
        fun section(title: CharSequence?, tiles: List<Tile>): Shelf {
            if (tiles.isEmpty()) return this
            if (title != null) {
                list.addView(context.mono(title).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }, llp(MATCH, WRAP).apply { topMargin = context.dp(if (list.childCount == 0) 0 else 16) })
            }
            for (pair in tiles.chunked(COLUMNS)) {
                val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
                for (i in 0 until COLUMNS) {
                    val tile = pair.getOrNull(i)
                    val lp = llp(0, WRAP, 1f).apply { if (i > 0) marginStart = context.dp(GAP) }
                    row.addView(if (tile == null) View(context) else tileView(tile), lp)
                }
                list.addView(row, llp(MATCH, WRAP).apply { topMargin = context.dp(if (list.childCount == 0) 0 else GAP) })
            }
            return this
        }

        fun show() {
            val scroll = ScrollView(context).apply {
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                addView(list)
            }
            sheet.add(scroll).open()
        }

        private fun tileView(tile: Tile): View = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val pad = context.dp(6)
            setPadding(pad, pad, pad, context.dp(10))
            background = ripple(context.dp(Nihil.Radius.ROW))
            isFocusable = true
            contentDescription = tile.said
            role(BUTTON)
            tile.preview.alpha = if (tile.on) FAINT else 1f
            addView(tile.preview, llp(MATCH, context.dp(PREVIEW)))
            addView(context.text(tile.label, Nihil.Text.BODY, if (tile.on) Nihil.FAINT else Nihil.INK).apply {
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, llp(MATCH, WRAP).apply { topMargin = context.dp(8) })
            setOnClickListener {
                sheet.dismiss()
                tile.pick()
            }
        }

        private companion object {
            const val COLUMNS = 2
            const val GAP = 8
            const val PREVIEW = 104
            const val FAINT = 0.4f
        }
    }

    /** One of NIHIL's drawn small, all of them at one scale: the widest, 4 columns of a phone, as wide as it can be. */
    class Preview(context: Context, private val offer: Offer) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val box = RectF()

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        override fun onDraw(canvas: Canvas) {
            val spec = Home.SPECS[offer.kind]
            val w = (spec?.natural?.w ?: WIDEST).toFloat()
            val h = (spec?.natural?.h?.takeIf { it > 0 } ?: offer.tall).toFloat()
            val scale = min(width / WIDEST, height / TALLEST)
            val left = (width - w * scale) / 2f
            val top = (height - h * scale) / 2f
            if (offer.card) {
                val line = context.dp(1f)
                box.set(left + line / 2, top + line / 2, left + w * scale - line / 2, top + h * scale - line / 2)
                val r = Nihil.Radius.DRAWER * scale
                paint.reset()
                paint.isAntiAlias = true
                paint.color = Nihil.VOID
                canvas.drawRoundRect(box, r, r, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = line
                paint.color = Nihil.LINE
                canvas.drawRoundRect(box, r, r, paint)
            }
            canvas.save()
            canvas.translate(left, top)
            canvas.scale(scale, scale)
            paint.reset()
            paint.isAntiAlias = true
            val sketch = offer.sketch
            if (sketch != null) {
                sketch.draw(canvas, w, h, paint, context)
            } else {
                val icon = LineIcon(offer.icon, Nihil.DIM)
                icon.setBounds((w / 2 - ICON).toInt(), (h / 2 - ICON).toInt(), (w / 2 + ICON).toInt(), (h / 2 + ICON).toInt())
                icon.draw(canvas)
            }
            canvas.restore()
        }

        private companion object {
            const val WIDEST = 372f
            const val TALLEST = 232f
            const val ICON = 20
        }
    }
}

/** NIHIL's own as the catalog draws them: shapes where the widget has words, as the desktop's previews. */
private object Sketches {
    private val rect = RectF()

    private fun bar(canvas: Canvas, paint: Paint, x: Float, y: Float, w: Float, h: Float, color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
        rect.set(x, y, x + w, y + h)
        canvas.drawRoundRect(rect, h / 2, h / 2, paint)
    }

    private fun icon(canvas: Canvas, shape: LineIcon.Shape, color: Int, cx: Float, cy: Float, half: Float) {
        val icon = LineIcon(shape, color)
        icon.setBounds((cx - half).toInt(), (cy - half).toInt(), (cx + half).toInt(), (cy + half).toInt())
        icon.draw(canvas)
    }

    /** The card: the time in dots, the date, the hairline, the battery's LEDs and the alarm, the unread apps. */
    val CLOCK = Catalog.Sketch { canvas, w, _, paint, context ->
        paint.typeface = Nihil.fonts(context).dot
        paint.textSize = 68f
        paint.textAlign = Paint.Align.CENTER
        paint.color = Nihil.INK
        canvas.drawText("12:30", w / 2, 76f, paint)
        bar(canvas, paint, w / 2 - 80, 92f, 160f, 10f, Nihil.DIM)
        bar(canvas, paint, 20f, 121f, w - 40, 1f, Nihil.LINE)
        for (i in 0 until 10) {
            paint.color = if (i < 7) Nihil.INK else Nihil.OFF
            canvas.drawCircle(23f + i * 9.5f, 140f, 2.6f, paint)
        }
        bar(canvas, paint, w - 84, 136f, 64f, 8f, Nihil.DIM)
        for (i in 0 until 3) bar(canvas, paint, 20f + i * 28, 160f, 18f, 18f, Nihil.FAINT)
    }

    /** A list: rows of an icon and a name, from the foot up. */
    val APPS = Catalog.Sketch { canvas, _, h, paint, _ ->
        val names = floatArrayOf(170f, 116f, 150f)
        for (i in 0 until 3) {
            val y = h - 38f - i * 52f
            bar(canvas, paint, 10f, y - 12f, 24f, 24f, Nihil.DIM)
            bar(canvas, paint, 50f, y - 8f, names[i], 16f, Nihil.INK)
        }
    }

    /** The phone's music: the cover in dots, the app, title and artist, the progress, and the three keys 16 apart. */
    val MEDIA = Catalog.Sketch { canvas, w, _, paint, _ ->
        paint.style = Paint.Style.FILL
        for (y in 0 until 16) for (x in 0 until 16) {
            val lit = (x - 9) * (x - 9) + (y - 6) * (y - 6) < 14
            paint.color = if (lit) Nihil.DIM else Nihil.OFF
            canvas.drawCircle(22f + x * 4, 20f + y * 4, if (lit) 1.6f else 1f, paint)
        }
        bar(canvas, paint, 100f, 26f, 48f, 8f, Nihil.MUTED)
        bar(canvas, paint, 100f, 44f, minOf(132f, w - 120f), 14f, Nihil.INK)
        bar(canvas, paint, 100f, 66f, minOf(96f, w - 120f), 10f, Nihil.DIM)
        val count = ((w - 45f) / 8f).toInt() + 1
        for (i in 0 until count) {
            paint.color = if (i < count / 3) Nihil.INK else Nihil.OFF
            canvas.drawCircle(22.5f + i * 8, 101f, if (i < count / 3) 2.5f else 1.5f, paint)
        }
        bar(canvas, paint, 20f, 136f, 64f, 8f, Nihil.MUTED)
        for (i in 0 until 3) {
            val cx = w - 20f - 24f - (2 - i) * 56f
            paint.style = Paint.Style.FILL
            paint.color = if (i == 1) Nihil.INK else Nihil.VOID
            canvas.drawCircle(cx, 140f, 20f, paint)
            if (i != 1) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1f
                paint.color = Nihil.LINE
                canvas.drawCircle(cx, 140f, 19.5f, paint)
            }
            val shape = when (i) { 0 -> LineIcon.Shape.PREVIOUS; 1 -> LineIcon.Shape.PAUSE; else -> LineIcon.Shape.NEXT }
            icon(canvas, shape, if (i == 1) Nihil.VOID else Nihil.DIM, cx, 140f, 10f)
        }
    }

    /** Today's total, and a week of 7 × 24 dots, lighter where the screen was on longer. */
    val USAGE = Catalog.Sketch { canvas, w, _, paint, _ ->
        bar(canvas, paint, 20f, 24f, 40f, 8f, Nihil.MUTED)
        bar(canvas, paint, w - 92f, 18f, 72f, 20f, Nihil.INK)
        val pitch = (w - 62f) / 24f
        paint.style = Paint.Style.FILL
        for (d in 0 until 7) {
            bar(canvas, paint, 20f, 54f + d * 14f + 3f, 8f, 8f, Nihil.MUTED)
            for (h in 0 until 24) {
                val on = (h in 8..10 || h in 19..22) && (d + h) % 3 != 0
                paint.color = if (on) (if ((d * h) % 2 == 0) Nihil.INK else Nihil.DIM) else Nihil.OFF
                canvas.drawCircle(42f + pitch * h + pitch / 2, 54f + d * 14f + 7f, if (on) minOf(pitch, 14f) * 0.3f else minOf(pitch, 14f) * 0.18f, paint)
            }
        }
    }

    /** The month, today in an ink circle and dots under three days, and three rows of what comes next. */
    val CALENDAR = Catalog.Sketch { canvas, w, _, paint, _ ->
        bar(canvas, paint, 20f, 20f, 92f, 8f, Nihil.MUTED)
        val cell = (w - 40f) / 7f
        paint.style = Paint.Style.FILL
        for (i in 0 until 7) bar(canvas, paint, 20f + cell * i + cell / 2 - 3f, 38f, 6f, 6f, Nihil.MUTED)
        for (i in 0 until 35) {
            val cx = 20f + cell * (i % 7) + cell / 2
            val cy = 52f + 34f * (i / 7) + 14f
            if (i == 17) {
                paint.color = Nihil.INK
                canvas.drawCircle(cx, cy, 11f, paint)
            }
            bar(canvas, paint, cx - 5f, cy - 4f, 10f, 8f, if (i == 17) Nihil.VOID else Nihil.INK)
            if (i == 9 || i == 17 || i == 24) {
                paint.color = Nihil.DIM
                canvas.drawCircle(cx, 52f + 34f * (i / 7 + 1) - 4f, 2f, paint)
            }
        }
        for (r in 0 until 3) {
            val y = 52f + 34f * 6 + 12f + r * 22f
            bar(canvas, paint, 20f, y, 64f, 8f, Nihil.DIM)
            bar(canvas, paint, 128f, y, minOf(150f, w - 148f), 8f, Nihil.INK)
        }
    }

    /** Four rows of dots, each with its name and its figure; the second's dots red. */
    val SYSTEM = Catalog.Sketch { canvas, w, _, paint, _ ->
        val fill = floatArrayOf(0.8f, 0.46f, 0.35f, 0.6f)
        for (row in 0 until 4) {
            val y = 26f + row * 26f
            bar(canvas, paint, 20f, y - 4f, 40f, 8f, Nihil.MUTED)
            bar(canvas, paint, w - 52f, y - 4f, 32f, 8f, Nihil.DIM)
            paint.style = Paint.Style.FILL
            val count = ((w - 142f + 3f) / 7f).toInt()
            for (i in 0 until count) {
                paint.color = when {
                    i >= (count * fill[row]).toInt() -> Nihil.OFF
                    row == 1 -> Nihil.SIGNAL
                    else -> Nihil.INK
                }
                canvas.drawCircle(72f + i * 7f, y, 2f, paint)
            }
        }
    }

    /** A column's name and count, and four cards, one line each. */
    val TASKS = Catalog.Sketch { canvas, w, _, paint, _ ->
        bar(canvas, paint, 20f, 22f, 64f, 8f, Nihil.MUTED)
        bar(canvas, paint, w - 32f, 22f, 12f, 8f, Nihil.DIM)
        val widths = floatArrayOf(0.7f, 0.5f, 0.82f, 0.4f)
        for (i in 0 until 4) bar(canvas, paint, 20f, 54f + i * 30f, (w - 40f) * widths[i], 12f, Nihil.INK)
    }

    /** The computer's name, what plays there with its cover in dots, the volume and four keys, one lit. */
    val DECK = Catalog.Sketch { canvas, w, _, paint, _ ->
        bar(canvas, paint, 20f, 20f, 110f, 14f, Nihil.INK)
        paint.style = Paint.Style.FILL
        for (y in 0 until 12) for (x in 0 until 12) {
            val lit = (x - 6) * (x - 6) + (y - 5) * (y - 5) < 10
            paint.color = if (lit) Nihil.DIM else Nihil.OFF
            canvas.drawCircle(22f + x * 4, 58f + y * 4, if (lit) 1.6f else 1f, paint)
        }
        bar(canvas, paint, 82f, 64f, 48f, 8f, Nihil.MUTED)
        bar(canvas, paint, 82f, 82f, minOf(140f, w - 102f), 12f, Nihil.INK)
        bar(canvas, paint, 20f, 136f, 56f, 8f, Nihil.MUTED)
        for (i in 0 until 10) {
            paint.color = if (i < 4) Nihil.INK else Nihil.OFF
            canvas.drawCircle(w - 96f - (9 - i) * 11f, 140f, 3f, paint)
        }
        bar(canvas, paint, w - 48f, 130f, 28f, 20f, Nihil.INK)
        val shapes = listOf(LineIcon.Shape.COFFEE, LineIcon.Shape.MOON, LineIcon.Shape.LOCK, LineIcon.Shape.FOCUS)
        for ((i, shape) in shapes.withIndex()) {
            val cx = 20f + 24f + i * 52f
            paint.style = Paint.Style.FILL
            paint.color = if (i == 0) Nihil.INK else Nihil.VOID
            canvas.drawCircle(cx, 184f, 20f, paint)
            if (i != 0) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1f
                paint.color = Nihil.LINE
                canvas.drawCircle(cx, 184f, 19.5f, paint)
            }
            icon(canvas, shape, if (i == 0) Nihil.VOID else Nihil.DIM, cx, 184f, 10f)
        }
    }

    /** A photo in dots, 12 in from its frame: a hill under a moon. */
    val PHOTO = Catalog.Sketch { canvas, w, h, paint, _ ->
        paint.style = Paint.Style.FILL
        val cols = ((w - 24f) / 4f).toInt()
        val rows = ((h - 24f) / 4f).toInt()
        for (y in 0 until rows) for (x in 0 until cols) {
            val fx = x / cols.toFloat()
            val fy = y / rows.toFloat()
            val hill = fy > 0.62f - 0.18f * kotlin.math.sin(fx * 3.1f)
            val moon = (fx - 0.72f) * (fx - 0.72f) * 4f + (fy - 0.28f) * (fy - 0.28f) * 9f < 0.07f
            val grey = when {
                moon -> Nihil.INK
                hill -> Nihil.DIM
                else -> Nihil.OFF
            }
            paint.color = grey
            canvas.drawCircle(14f + x * 4, 14f + y * 4, if (grey == Nihil.OFF) 1f else 1.6f, paint)
        }
    }

    /** A note: its two keys, a title and three tasks, the second ticked. */
    val NOTE = Catalog.Sketch { canvas, w, _, paint, _ ->
        for ((i, shape) in listOf(LineIcon.Shape.PENCIL, LineIcon.Shape.PLUS).withIndex()) {
            val cx = w - 32f - i * 34f
            paint.style = Paint.Style.FILL
            paint.color = Nihil.SURFACE
            canvas.drawCircle(cx, 30f, 14f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1f
            paint.color = Nihil.LINE
            canvas.drawCircle(cx, 30f, 13.5f, paint)
            icon(canvas, shape, Nihil.DIM, cx, 30f, 7f)
        }
        bar(canvas, paint, 22f, 58f, 84f, 14f, Nihil.INK)
        val tasks = floatArrayOf(56f, 44f, 62f)
        for (i in 0 until 3) {
            val y = 86f + i * 22f
            icon(canvas, if (i == 1) LineIcon.Shape.TICKED else LineIcon.Shape.BOX, if (i == 1) Nihil.INK else Nihil.DIM, 29f, y + 6f, 8f)
            bar(canvas, paint, 44f, y + 2f, tasks[i], 8f, Nihil.DIM)
        }
    }
}
