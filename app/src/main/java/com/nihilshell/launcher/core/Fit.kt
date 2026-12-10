package com.nihilshell.launcher.core

/** What large text asks of a layout: fewer columns, and display text that still fits. */
object Fit {
    /** How many cells of [cell] fit in [room] when the text is [scale] times its size: not fewer than [least], or one fewer from 1.3 and two from 1.8. */
    fun columns(room: Float, cell: Float, scale: Float, least: Int, most: Int = Int.MAX_VALUE): Int {
        val s = scale.coerceAtLeast(1f)
        val floor = (least - if (s >= 1.8f) 2 else if (s >= 1.3f) 1 else 0).coerceAtLeast(1)
        return (room / (cell * s)).toInt().coerceIn(floor, most.coerceAtLeast(floor))
    }

    /** Text [wanted] big, or smaller so that its [widest] run fits in [room]. */
    fun shrink(wanted: Float, widest: Float, room: Float): Float =
        if (room > 0f && widest > room) wanted * room / widest else wanted
}
