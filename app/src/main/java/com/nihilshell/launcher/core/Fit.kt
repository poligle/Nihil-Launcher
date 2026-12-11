package com.nihilshell.launcher.core

import kotlin.math.max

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

    /**
     * A camera frame [frameW]×[frameH] drawn over a view [viewW]×[viewH]: Android stretches it there, turned by
     * the sensor's [sensor] degrees. Scale by [Turn.scaleX] and [Turn.scaleY], turn by [Turn.degrees] for the
     * screen's [rotation] (0 to 3), then scale by [Turn.cover]: upright, not stretched, filling the view.
     */
    fun preview(viewW: Float, viewH: Float, frameW: Int, frameH: Int, sensor: Int, rotation: Int): Turn {
        val sideways = sensor % 180 != 0
        val w = (if (sideways) frameH else frameW).toFloat()
        val h = (if (sideways) frameW else frameH).toFloat()
        val quarter = rotation % 2 != 0
        val cover = max(viewW / (if (quarter) h else w), viewH / (if (quarter) w else h))
        return Turn(w / viewW, h / viewH, -90f * (rotation % 4), cover)
    }

    class Turn(val scaleX: Float, val scaleY: Float, val degrees: Float, val cover: Float)
}
