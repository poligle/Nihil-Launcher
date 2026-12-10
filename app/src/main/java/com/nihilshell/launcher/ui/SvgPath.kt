package com.nihilshell.launcher.ui

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** SVG path data as moves, lines and cubics, quadratics and arcs made cubics: the desktop's glyphs, drawn here. */
object SvgPath {
    sealed class Op {
        data class Move(val x: Float, val y: Float) : Op()
        data class Line(val x: Float, val y: Float) : Op()
        data class Cubic(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x: Float, val y: Float) : Op()
        data object Close : Op()
    }

    class Error(message: String) : Exception(message)

    fun parse(d: String): List<Op> = Reader(d).read()

    private class Reader(private val s: String) {
        private var i = 0
        private val out = ArrayList<Op>()
        private var x = 0.0
        private var y = 0.0
        private var startX = 0.0
        private var startY = 0.0
        private var controlX = 0.0      // the last control point, for S and T
        private var controlY = 0.0
        private var last = ' '

        fun read(): List<Op> {
            var command = ' '
            while (true) {
                skip()
                if (i >= s.length) break
                val c = s[i]
                if (c.isLetter()) {
                    command = c
                    i++
                } else if (command == ' ' || command == 'Z' || command == 'z') {
                    throw Error("a number with no command at $i")
                }
                step(command)
                // After a move, more pairs are lines.
                if (command == 'M') command = 'L'
                if (command == 'm') command = 'l'
            }
            return out
        }

        private fun step(command: Char) {
            val relative = command.isLowerCase()
            val dx = if (relative) x else 0.0
            val dy = if (relative) y else 0.0
            when (command.uppercaseChar()) {
                'M' -> {
                    x = number() + dx
                    y = number() + dy
                    startX = x
                    startY = y
                    out += Op.Move(x.toFloat(), y.toFloat())
                }
                'L' -> line(number() + dx, number() + dy)
                'H' -> line(number() + dx, y)
                'V' -> line(x, number() + dy)
                'C' -> cubic(number() + dx, number() + dy, number() + dx, number() + dy, number() + dx, number() + dy)
                'S' -> {
                    val (x1, y1) = reflected("CS")
                    cubic(x1, y1, number() + dx, number() + dy, number() + dx, number() + dy)
                }
                'Q' -> quad(number() + dx, number() + dy, number() + dx, number() + dy)
                'T' -> {
                    val (x1, y1) = reflected("QT")
                    quad(x1, y1, number() + dx, number() + dy)
                }
                'A' -> {
                    val rx = number()
                    val ry = number()
                    val angle = number()
                    val large = flag()
                    val sweep = flag()
                    arc(rx, ry, angle, large, sweep, number() + dx, number() + dy)
                }
                'Z' -> {
                    out += Op.Close
                    x = startX
                    y = startY
                }
                else -> throw Error("unknown command '$command'")
            }
            last = command.uppercaseChar()
        }

        private fun reflected(after: String): Pair<Double, Double> =
            if (last in after) Pair(2 * x - controlX, 2 * y - controlY) else Pair(x, y)

        private fun line(toX: Double, toY: Double) {
            x = toX
            y = toY
            out += Op.Line(x.toFloat(), y.toFloat())
        }

        private fun cubic(x1: Double, y1: Double, x2: Double, y2: Double, toX: Double, toY: Double) {
            out += Op.Cubic(x1.toFloat(), y1.toFloat(), x2.toFloat(), y2.toFloat(), toX.toFloat(), toY.toFloat())
            controlX = x2
            controlY = y2
            x = toX
            y = toY
        }

        private fun quad(qx: Double, qy: Double, toX: Double, toY: Double) {
            out += Op.Cubic(
                (x + 2 * (qx - x) / 3).toFloat(), (y + 2 * (qy - y) / 3).toFloat(),
                (toX + 2 * (qx - toX) / 3).toFloat(), (toY + 2 * (qy - toY) / 3).toFloat(),
                toX.toFloat(), toY.toFloat(),
            )
            controlX = qx
            controlY = qy
            x = toX
            y = toY
        }

        /** An arc from where the pen is, as cubics of a quarter turn at most (SVG's appendix B.2.4). */
        private fun arc(rxIn: Double, ryIn: Double, degrees: Double, large: Boolean, sweep: Boolean, toX: Double, toY: Double) {
            var rx = abs(rxIn)
            var ry = abs(ryIn)
            if (x == toX && y == toY) return
            if (rx == 0.0 || ry == 0.0) return line(toX, toY)
            val phi = degrees * PI / 180
            val cosPhi = cos(phi)
            val sinPhi = sin(phi)
            val hx = (x - toX) / 2
            val hy = (y - toY) / 2
            val x1 = cosPhi * hx + sinPhi * hy
            val y1 = -sinPhi * hx + cosPhi * hy
            val lambda = x1 * x1 / (rx * rx) + y1 * y1 / (ry * ry)
            if (lambda > 1) {
                rx *= sqrt(lambda)
                ry *= sqrt(lambda)
            }
            val num = rx * rx * ry * ry - rx * rx * y1 * y1 - ry * ry * x1 * x1
            val den = rx * rx * y1 * y1 + ry * ry * x1 * x1
            val coef = sqrt(maxOf(0.0, num / den)) * if (large == sweep) -1 else 1
            val cxp = coef * rx * y1 / ry
            val cyp = -coef * ry * x1 / rx
            val cx = cosPhi * cxp - sinPhi * cyp + (x + toX) / 2
            val cy = sinPhi * cxp + cosPhi * cyp + (y + toY) / 2
            val ux = (x1 - cxp) / rx
            val uy = (y1 - cyp) / ry
            val vx = (-x1 - cxp) / rx
            val vy = (-y1 - cyp) / ry
            val start = atan2(uy, ux)
            var turn = atan2(ux * vy - uy * vx, ux * vx + uy * vy)
            if (!sweep && turn > 0) turn -= 2 * PI
            if (sweep && turn < 0) turn += 2 * PI
            val parts = maxOf(1, ceil(abs(turn) / (PI / 2) - 1e-9).toInt())
            val delta = turn / parts
            val t = 4.0 / 3.0 * tan(delta / 4)
            fun px(a: Double, b: Double) = cx + rx * a * cosPhi - ry * b * sinPhi
            fun py(a: Double, b: Double) = cy + rx * a * sinPhi + ry * b * cosPhi
            var a1 = start
            for (k in 1..parts) {
                val a2 = start + delta * k
                val c1 = cos(a1)
                val s1 = sin(a1)
                val c2 = cos(a2)
                val s2 = sin(a2)
                val endX = if (k == parts) toX else px(c2, s2)
                val endY = if (k == parts) toY else py(c2, s2)
                cubic(px(c1 - t * s1, s1 + t * c1), py(c1 - t * s1, s1 + t * c1), px(c2 + t * s2, s2 - t * c2), py(c2 + t * s2, s2 - t * c2), endX, endY)
                a1 = a2
            }
        }

        private fun skip() {
            while (i < s.length && (s[i].isWhitespace() || s[i] == ',')) i++
        }

        private fun flag(): Boolean {
            skip()
            if (i >= s.length || (s[i] != '0' && s[i] != '1')) throw Error("a flag at $i")
            return s[i++] == '1'
        }

        private fun number(): Double {
            skip()
            val start = i
            if (i < s.length && (s[i] == '-' || s[i] == '+')) i++
            var digits = false
            while (i < s.length && s[i].isDigit()) {
                i++
                digits = true
            }
            if (i < s.length && s[i] == '.') {
                i++
                while (i < s.length && s[i].isDigit()) {
                    i++
                    digits = true
                }
            }
            if (digits && i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                var j = i + 1
                if (j < s.length && (s[j] == '-' || s[j] == '+')) j++
                if (j < s.length && s[j].isDigit()) {
                    i = j
                    while (i < s.length && s[i].isDigit()) i++
                }
            }
            if (!digits) throw Error("a number at $start")
            return s.substring(start, i).toDouble()
        }
    }
}
