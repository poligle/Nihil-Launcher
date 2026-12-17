package com.nihilshell.launcher.core

import kotlin.math.floor

/**
 * Where the home's things go: the desktop's Desk.js on columns. Across, whole columns; down, dp on a
 * grid of [STEP], [GAP] clear of each other, each kept by the edge, top or bottom, it is nearest to.
 */
object HomeGrid {
    const val GAP = 16
    const val STEP = 8
    /** From the frame to the grid: at the sides and the top, the card's margin; at the foot, the favourites'. */
    const val SIDE = 14
    const val FOOT = 22
    /** The frame's least edges, as LauncherActivity draws it. */
    const val FRAME_SIDE = 6
    const val FRAME_TOP = 24
    const val FRAME_BOTTOM = 10
    /** A step up or down without dragging (TalkBack, the keyboard), where nothing is in the way. */
    const val NUDGE = 48

    enum class Edge { TOP, BOTTOM }

    enum class Way { LEFT, RIGHT, UP, DOWN }

    /** A box on a page: [x] and [w] in columns, [y] and [h] in dp from the top. */
    data class Box(val x: Int, val y: Int, val w: Int, val h: Int) {
        val right: Int get() = x + w
        val bottom: Int get() = y + h
    }

    /** A place as it is kept: its column, and how far it is from [edge]. */
    data class Place(val x: Int, val y: Int, val edge: Edge)

    /** A place kept, put on a page of this size: where, and whether that pushed it in from an edge. */
    data class Spot(val x: Int, val y: Int, val pushed: Boolean)

    /** A page's grid: [columns] of [column] dp and [height] dp tall. */
    data class Desk(val columns: Int, val column: Float, val height: Int) {
        val pitch: Float get() = column + GAP
        val width: Float get() = columns * column + (columns - 1) * GAP
    }

    /** The class of a grid [room] dp wide: 4 columns on a phone, 6 and 8 wider; with large text, fewer, as the drawer. */
    fun columns(room: Float, fontScale: Float): Int {
        val wide = room / fontScale.coerceIn(1f, 1.5f)
        return when {
            wide < 520f -> 4
            wide < 760f -> 6
            else -> 8
        }
    }

    /** The frame's edges from the system's bars, in dp: what LauncherActivity.applyInsets does. */
    fun frame(left: Float, top: Float, right: Float, bottom: Float): FloatArray =
        floatArrayOf(maxOf(left, FRAME_SIDE.toFloat()), maxOf(top, FRAME_TOP.toFloat()), maxOf(right, FRAME_SIDE.toFloat()), maxOf(bottom, FRAME_BOTTOM.toFloat()))

    /** A page's grid in a window [width] × [height] dp, inside the frame [edges] (left, top, right, bottom). */
    fun desk(width: Float, height: Float, edges: FloatArray, fontScale: Float): Desk {
        val room = width - edges[0] - edges[2] - 2 * SIDE
        val columns = columns(room, fontScale)
        val column = (room - (columns - 1) * GAP) / columns
        return Desk(columns, column, floor(height - edges[1] - edges[3] - SIDE - FOOT).toInt())
    }

    /** How many columns [dp] takes, near enough. */
    fun span(dp: Float, desk: Desk): Int = half(((dp + GAP) / desk.pitch).toDouble()).toInt().coerceIn(1, desk.columns)

    /** How wide [columns] are, in dp. */
    fun width(columns: Int, desk: Desk): Float = columns * desk.column + (columns - 1) * GAP

    /** Rounded as JavaScript rounds, halves up: the shell's grid, the same places. */
    fun half(v: Double): Double = floor(v + 0.5)

    fun clear(box: Box, others: List<Box>, gap: Int = GAP): Boolean = others.all { o ->
        box.x + box.w <= o.x || box.x >= o.x + o.w || box.y + box.h + gap <= o.y || box.y >= o.y + o.h + gap
    }

    /** [v] on the grid between 0 and [far], where one up against the foot starts: counted from the nearer end. */
    fun grid(v: Int, far: Int, round: (Double) -> Double = ::half): Int =
        if (v <= far - v) (round(v / STEP.toDouble()) * STEP).toInt() else far + (round((v - far) / STEP.toDouble()) * STEP).toInt()

    /** The place on the grid nearest (x, y) where a w × h box fits on a page [height] tall, or null if there is none. */
    fun room(w: Int, h: Int, x: Int, y: Int, others: List<Box>, desk: Desk, height: Int = desk.height): Box? {
        val fx = desk.columns - w
        val fy = height - h
        if (fx < 0 || fy < 0) return null
        return nearest(w, h, x.coerceIn(0, fx), grid(y, fy).coerceIn(0, fy), others, desk, height)
    }

    /**
     * The place nearest (x, y) where a w × h box fits, or null. Across, every column is tried; down, as the
     * shell does: level with y, against an edge, or a gap from another box, which is all the nearest can be.
     */
    fun nearest(w: Int, h: Int, x: Int, y: Int, others: List<Box>, desk: Desk, height: Int = desk.height): Box? {
        fun fits(px: Int, py: Int) = px >= 0 && py >= 0 && px + w <= desk.columns && py + h <= height && clear(Box(px, py, w, h), others)
        if (fits(x, y)) return Box(x, y, w, h)
        val ys = LinkedHashSet<Int>().apply {
            add(y)
            add(0)
            add(height - h)
            for (o in others) {
                add(o.y + o.h + GAP)
                add(o.y - GAP - h)
            }
        }
        var best: Box? = null
        var far = Double.MAX_VALUE
        for (px in 0..desk.columns - w) {
            for (py in ys) {
                val dx = (px - x) * desk.pitch.toDouble()
                val dy = (py - y).toDouble()
                val d = dx * dx + dy * dy
                if (d < far && fits(px, py)) {
                    best = Box(px, py, w, h)
                    far = d
                }
            }
        }
        return best
    }

    /** Beside a box, right of it or left, if there's room; else under it or over it; else the nearest; null if nowhere. */
    fun beside(box: Box, w: Int, h: Int, others: List<Box>, desk: Desk): Box? {
        val all = others + box
        val ways = listOf(Box(box.x + box.w, box.y, w, h), Box(box.x - w, box.y, w, h), Box(box.x, box.y + box.h + GAP, w, h), Box(box.x, box.y - GAP - h, w, h))
        ways.firstOrNull { it.x >= 0 && it.y >= 0 && it.right <= desk.columns && it.bottom <= desk.height && clear(it, all) }?.let { return it }
        return room(w, h, box.x + box.w, box.y, all, desk)
    }

    fun flip(box: Box, height: Int): Box = box.copy(y = height - box.y - box.h)

    /** What a resize from the corner comes to: its columns, its height, and whether the height went as far as it can. */
    data class Stretch(val w: Int, val h: Int, val stopped: Boolean)

    /**
     * One made to any shape as its corner goes [dx] columns and [dy] dp from [from]. Kept by the top, its top
     * left stays and it grows down; kept by the bottom, its bottom left stays and it grows up (the corner is the
     * one facing the middle). Within the page, and against each one it would run into, back to its edge on the
     * side that gives up less, as the shell's. Stopped: as tall as it can be there, which keeps it so.
     */
    fun stretched(from: Box, edge: Edge, leastW: Int, leastH: Int, dx: Int, dy: Int, others: List<Box>, desk: Desk): Stretch {
        if (edge == Edge.BOTTOM) {
            val flipped = stretched(flip(from, desk.height), Edge.TOP, leastW, leastH, dx, -dy, others.map { flip(it, desk.height) }, desk)
            return flipped
        }
        val wanted = from.h + dy
        var w = (from.w + dx).coerceAtLeast(leastW).coerceAtMost(desk.columns - from.x)
        var h = wanted.coerceAtLeast(leastH).coerceAtMost(desk.height - from.y)
        for (o in others) {
            // Left of it or over it, never in the way; in the way from the start, nothing to keep clear.
            if (o.x + o.w <= from.x || o.y + o.h + GAP <= from.y) continue
            if (from.x + from.w > o.x && from.y + from.h + GAP > o.y) continue
            if (from.x + w <= o.x || from.y + h + GAP <= o.y) continue
            val across = o.x - from.x
            val under = o.y - GAP - from.y
            if (across >= leastW && ((w - across) * desk.pitch <= h - under || under < leastH)) w = across else h = maxOf(leastH, under)
        }
        val most = tallest(Box(from.x, from.y, w, leastH), others, desk.height)
        val stopped = wanted >= most
        val snapped = if (stopped) most else maxOf(leastH, (h / STEP) * STEP)
        return Stretch(maxOf(leastW, w), maxOf(leastH, minOf(snapped, most)), stopped)
    }

    /** How tall a box can get from its top down before it runs into another, or the foot of a page [height] tall. */
    fun tallest(box: Box, others: List<Box>, height: Int): Int {
        var most = height - box.y
        for (o in others) {
            if (o.x + o.w <= box.x || o.x >= box.x + box.w) continue
            if (o.y + o.h + GAP <= box.y) continue
            if (o.y >= box.y) most = minOf(most, o.y - GAP - box.y)
        }
        return most
    }

    /**
     * One whose height follows what's in it, made wider or narrower: the most columns toward [dx] it can
     * take with the height [tall] gives it there, kept by its [edge], within the page and clear of the others.
     */
    fun widened(from: Box, edge: Edge, leastW: Int, dx: Int, tall: (Int) -> Int, others: List<Box>, desk: Desk): Box {
        val wanted = (from.w + dx).coerceIn(leastW, desk.columns - from.x)
        var best = from
        val way = if (wanted >= from.w) 1 else -1
        var w = from.w
        while (w != wanted) {
            w += way
            val h = tall(w)
            val y = if (edge == Edge.BOTTOM) from.bottom - h else from.y
            val box = Box(from.x, y, w, h)
            if (y < 0 || box.bottom > desk.height || !clear(box, others)) break
            best = box
        }
        return best
    }

    /** How a box is kept: by the edge, top or bottom, it's nearest to; level, by the top. */
    fun anchor(box: Box, height: Int): Place {
        val below = height - box.y - box.h
        return if (below < box.y) Place(box.x, maxOf(0, below), Edge.BOTTOM) else Place(box.x, maxOf(0, box.y), Edge.TOP)
    }

    /** Where a place kept puts a w × h box on this page, within it, and whether that pushed it in. */
    fun spot(at: Place, w: Int, h: Int, desk: Desk): Spot {
        val x = at.x
        val y = if (at.edge == Edge.BOTTOM) desk.height - h - at.y else at.y
        val inX = x.coerceIn(0, maxOf(0, desk.columns - w))
        val inY = y.coerceIn(0, maxOf(0, desk.height - h))
        return Spot(inX, inY, inX != x || inY != y)
    }

    /**
     * The first place free going down the columns from the left, one after the other: in each, at the top or a
     * gap under another box; from the foot up instead, for one that was kept by the foot. null if none has room.
     */
    fun column(w: Int, h: Int, others: List<Box>, desk: Desk, edge: Edge = Edge.TOP): Box? {
        if (edge == Edge.BOTTOM) return column(w, h, others.map { flip(it, desk.height) }, desk, Edge.TOP)?.let { flip(it, desk.height) }
        val ys = (listOf(0) + others.map { it.y + it.h + GAP }).distinct().sorted()
        for (x in 0..desk.columns - w) {
            for (y in ys) {
                val box = Box(x, y, w, h)
                if (y + h <= desk.height && clear(box, others)) return box
            }
        }
        return null
    }

    /** One step [way] without dragging: a column across; down or up, [NUDGE] in the open, or past the next one in the way. */
    fun step(box: Box, way: Way, others: List<Box>, desk: Desk): Box? {
        fun ok(b: Box) = b.x >= 0 && b.y >= 0 && b.right <= desk.columns && b.bottom <= desk.height && clear(b, others)
        return when (way) {
            Way.LEFT, Way.RIGHT -> {
                val by = if (way == Way.LEFT) -1 else 1
                generateSequence(box.x + by) { it + by }.takeWhile { it >= 0 && it + box.w <= desk.columns }
                    .map { box.copy(x = it) }.firstOrNull { ok(it) }
            }
            Way.UP, Way.DOWN -> {
                val up = way == Way.UP
                val stops = LinkedHashSet<Int>().apply {
                    add(if (up) box.y - NUDGE else box.y + NUDGE)
                    add(if (up) 0 else desk.height - box.h)
                    for (o in others) {
                        add(o.y + o.h + GAP)
                        add(o.y - GAP - box.h)
                    }
                }
                stops.map { if (up) maxOf(0, it) else minOf(desk.height - box.h, it) }
                    .filter { if (up) it < box.y else it > box.y }
                    .sortedBy { if (up) -it else it }
                    .map { box.copy(y = it) }.firstOrNull { ok(it) }
            }
        }
    }

    /**
     * A thing to lay out: [w] columns and [h] dp, or at least [least] dp to the next one ([fill]); [at] as kept
     * in this class, or null; [from], the edge it was kept by elsewhere, for one with no place here; [gives],
     * whether it may be shorter, down to [least], to keep its place.
     */
    data class Card(
        val name: String,
        val w: Int,
        val h: Int,
        val at: Place?,
        val fill: Boolean = false,
        val least: Int = h,
        val gives: Boolean = false,
        val from: Edge = Edge.TOP,
        val leastW: Int = w,
        val tall: ((Int) -> Int)? = null,
    )

    /** Where one shows: its box, and [below] when the page had no room for it and it went under everything. */
    data class Laid(val box: Box, val below: Boolean = false)

    class Layout(val laid: Map<String, Laid>, val height: Int)

    /**
     * Where each card shows on a page, by name, as Desk.layout: those kept go where their edges put them, first
     * those that fit there and then those pushed in, each time those nearest their corners first. One that runs
     * into one laid before it first gives up height, if it may, and else goes to the nearest place free. Then
     * those never put anywhere go down the columns, in the order they came. Then those that reach to the next
     * one take what's left. With no room anywhere, one goes under everything and the page grows: the shell
     * leaves it over another, the home scrolls.
     */
    fun layout(cards: List<Card>, desk: Desk): Layout {
        val out = LinkedHashMap<String, Laid>()
        val laid = ArrayList<Box>()
        val homeless = ArrayList<Card>()
        fun lay(card: Card, box: Box) {
            out[card.name] = Laid(box)
            laid += box
        }
        fun corner(card: Card, spot: Spot): Float =
            minOf(spot.x, desk.columns - spot.x - card.w) * desk.pitch + (card.at?.y ?: 0)

        val fixed = cards.filter { !it.fill }
        val kept = fixed.filter { it.at != null }.map { it to spot(it.at!!, it.w, it.h, desk) }
            .sortedWith(compareBy<Pair<Card, Spot>>({ corner(it.first, it.second) }, { it.second.y }, { it.second.x }))
        for (pushed in listOf(false, true)) {
            for ((card, spot) in kept) {
                if (spot.pushed != pushed) continue
                val box = Box(spot.x, spot.y, card.w, card.h)
                when {
                    clear(box, laid) -> lay(card, box)
                    else -> {
                        val given = if (card.gives) shorter(box, card, laid, desk) else null
                        val near = given ?: nearest(box.w, box.h, box.x, box.y, laid, desk)
                        if (near != null) lay(card, near) else homeless += card
                    }
                }
            }
        }
        for (card in fixed.filter { it.at == null }) {
            val box = pack(card, laid, desk)
            if (box != null) lay(card, box) else homeless += card
        }
        val fills = cards.filter { it.fill }
        for (card in fills.filter { it.at != null } + fills.filter { it.at == null }) {
            val box = filled(card, laid, desk)
            if (box != null) lay(card, box) else homeless += card
        }
        var foot = laid.maxOfOrNull { it.bottom } ?: 0
        for (card in homeless) {
            val h = if (card.fill) card.least else card.h
            val x = (card.at?.x ?: 0).coerceIn(0, maxOf(0, desk.columns - card.w))
            val box = Box(x, if (laid.isEmpty()) 0 else foot + GAP, card.w, h)
            out[card.name] = Laid(box, below = true)
            laid += box
            foot = box.bottom
        }
        return Layout(out, maxOf(desk.height, laid.maxOfOrNull { it.bottom } ?: 0))
    }

    /**
     * One with no place in this class, down the columns: as it is; else, if it may, at its least height and as
     * tall as there's room up to its own; else narrower, column by column down to its least, with the height
     * that width gives it; else the nearest place free to the top left.
     */
    private fun pack(card: Card, laid: List<Box>, desk: Desk): Box? {
        for (w in card.w downTo minOf(card.w, card.leastW)) {
            val h = if (w == card.w) card.h else card.tall?.invoke(w) ?: card.h
            column(w, h, laid, desk, card.from)?.let { return it }
            if (card.gives && card.least < h) {
                val flipped = card.from == Edge.BOTTOM
                val others = if (flipped) laid.map { flip(it, desk.height) } else laid
                column(w, card.least, others, desk)?.let { b ->
                    val got = b.copy(h = minOf(h, tallest(b, others, desk.height)))
                    return if (flipped) flip(got, desk.height) else got
                }
            }
        }
        return room(card.w, card.h, 0, 0, laid, desk)
    }

    /** A box that ran into others, made shorter from the side away from its edge, if that clears them at [Card.least] or more. */
    private fun shorter(box: Box, card: Card, laid: List<Box>, desk: Desk): Box? {
        val edge = card.at?.edge ?: Edge.TOP
        val flipped = edge == Edge.BOTTOM
        val b = if (flipped) flip(box, desk.height) else box
        val others = if (flipped) laid.map { flip(it, desk.height) } else laid
        if (!clear(Box(b.x, b.y, b.w, card.least), others)) return null
        val h = minOf(b.h, tallest(Box(b.x, b.y, b.w, card.least), others, desk.height))
        if (h < card.least) return null
        val got = Box(b.x, b.y, b.w, h)
        return if (flipped) flip(got, desk.height) else got
    }

    /** One that reaches to the next: at its place, or where the columns have room, then as far as it can go. */
    private fun filled(card: Card, laid: List<Box>, desk: Desk): Box? {
        val edge = card.at?.edge ?: card.from
        val flipped = edge == Edge.BOTTOM
        val others = if (flipped) laid.map { flip(it, desk.height) } else laid
        val at = card.at?.let { spot(Place(it.x, it.y, Edge.TOP), card.w, card.least, desk) }
        var start = at?.let { Box(it.x, it.y, card.w, card.least) }
        if (start == null || !clear(start, others)) {
            start = if (at == null) column(card.w, card.least, others, desk) else nearest(card.w, card.least, at.x, at.y, others, desk)
        }
        start ?: return null
        val got = start.copy(h = maxOf(card.least, tallest(start, others, desk.height)))
        return if (flipped) flip(got, desk.height) else got
    }
}
