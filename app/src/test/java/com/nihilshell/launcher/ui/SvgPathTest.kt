package com.nihilshell.launcher.ui

import com.nihilshell.launcher.ui.SvgPath.Op
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

class SvgPathTest {
    private fun end(op: Op): Pair<Float, Float> = when (op) {
        is Op.Move -> op.x to op.y
        is Op.Line -> op.x to op.y
        is Op.Cubic -> op.x to op.y
        Op.Close -> error("no point")
    }

    @Test
    fun linesAbsoluteAndRelativeAndAfterAClose() {
        assertEquals(
            listOf(Op.Move(1f, 2f), Op.Line(3f, 4f), Op.Line(5f, 4f), Op.Line(5f, 3f), Op.Close, Op.Move(2f, 3f), Op.Line(3f, 4f), Op.Line(3f, 6f)),
            SvgPath.parse("M1,2 3,4 h2 v-1 z m1,1 l1,1 V6"),
        )
    }

    @Test
    fun numbersAsMinifiersWriteThem() {
        assertEquals(listOf(Op.Move(0.5f, 0.5f), Op.Line(-1f, 10f)), SvgPath.parse("M.5.5L-1 1e1"))
    }

    @Test
    fun curvesAndTheirReflections() {
        val s = SvgPath.parse("M0,0 C1,1 2,1 3,0 S5,-1 6,0")
        assertEquals(Op.Cubic(4f, -1f, 5f, -1f, 6f, 0f), s[2])
        assertEquals(Op.Cubic(2f, 2f, 4f, 2f, 6f, 0f), SvgPath.parse("M0,0 Q3,3 6,0")[1])
        assertEquals(Op.Cubic(8f, -2f, 10f, -2f, 12f, 0f), SvgPath.parse("M0,0 Q3,3 6,0 T12,0")[2])
    }

    @Test
    fun anArcIsCubicsOnItsCircle() {
        val half = SvgPath.parse("M0,0 A5,5 0 0,1 10,0")
        assertEquals(3, half.size)
        val (mx, my) = end(half[1])
        assertEquals(5f, mx, 1e-4f)
        assertEquals(-5f, my, 1e-4f)
        assertEquals(10f to 0f, end(half[2]))
        val first = half[1] as Op.Cubic
        // The middle of a quarter's cubic is within a hundredth of the circle.
        val x = 0.125f * 0f + 0.375f * first.x1 + 0.375f * first.x2 + 0.125f * first.x
        val y = 0.125f * 0f + 0.375f * first.y1 + 0.375f * first.y2 + 0.125f * first.y
        assertEquals(5.0, hypot((x - 5f).toDouble(), y.toDouble()), 0.01)
        // The other way round, and the large one with packed flags.
        assertEquals(5f, end(SvgPath.parse("M0,0 A5,5 0 0,0 10,0")[1]).second, 1e-4f)
        val large = SvgPath.parse("M0,0a5 5 0 1010 0")
        assertEquals(10f to 0f, end(large.last()))
    }

    @Test
    fun whatIsNotAPathSaysSo() {
        for (bad in listOf("M0", "X1,2", "5,5", "M0,0 A5,5 0 2,0 10,0")) {
            assertTrue(bad, runCatching { SvgPath.parse(bad) }.exceptionOrNull() is SvgPath.Error)
        }
    }

    @Test
    fun everyIconIsInItsSquare() {
        for (shape in LineIcon.Shape.entries) {
            val ops = SvgPath.parse(shape.d)
            assertTrue(shape.name, ops.first() is Op.Move)
            for (op in ops) {
                if (op == Op.Close) continue
                val (x, y) = end(op)
                assertTrue("${shape.name} $op", x in 0f..24f && y in 0f..24f)
            }
        }
    }

    @Test
    fun theDrawablesAreTheSameGlyphs() {
        val res = listOf("src/main/res", "app/src/main/res").map(::File).firstOrNull { it.isDirectory }
        assumeTrue(res != null)
        val path = Regex("android:pathData=\"([^\"]+)\"")
        for ((file, shape) in listOf("mdi_lock" to LineIcon.Shape.LOCK, "mdi_download" to LineIcon.Shape.SAVE,
                "mdi_swap" to LineIcon.Shape.SWAP, "mdi_bullseye" to LineIcon.Shape.FOCUS)) {
            val xml = File(res, "drawable/$file.xml").readText()
            assertEquals(file, shape.d, path.find(xml)!!.groupValues[1])
        }
    }
}
