package com.nihilshell.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FitTest {
    @Test
    fun largeTextMeansFewerColumns() {
        assertEquals(4, Fit.columns(400f, 92f, 1f, least = 4))
        assertEquals(8, Fit.columns(800f, 92f, 1f, least = 4))
        assertEquals(6, Fit.columns(800f, 92f, 1.3f, least = 4))
        assertEquals(4, Fit.columns(800f, 92f, 2f, least = 4))
    }

    @Test
    fun aPhoneLosesColumnsToLargeTextToo() {
        assertEquals(4, Fit.columns(320f, 92f, 1f, least = 4))
        assertEquals(3, Fit.columns(320f, 92f, 1.3f, least = 4))
        assertEquals(2, Fit.columns(320f, 92f, 2f, least = 4))
    }

    @Test
    fun smallTextKeepsTheDesignedColumns() {
        assertEquals(8, Fit.columns(800f, 92f, 0.85f, least = 4))
    }

    @Test
    fun columnsStayInTheirBounds() {
        assertEquals(4, Fit.columns(100f, 84f, 1f, least = 4, most = 10))
        assertEquals(10, Fit.columns(2000f, 84f, 1f, least = 4, most = 10))
    }

    @Test
    fun displayTextShrinksOnlyWhenItDoesNotFit() {
        assertEquals(100f, Fit.shrink(100f, widest = 250f, room = 300f), 0.001f)
        assertEquals(75f, Fit.shrink(100f, widest = 400f, room = 300f), 0.001f)
        assertEquals(100f, Fit.shrink(100f, widest = 400f, room = 0f), 0.001f)
    }

    /** What the view shows of the frame: its size once scaled, turned and covered. */
    private fun shown(view: Pair<Float, Float>, turn: Fit.Turn): Pair<Float, Float> {
        val w = view.first * turn.scaleX
        val h = view.second * turn.scaleY
        val quarter = (turn.degrees / 90f).toInt() % 2 != 0
        return if (quarter) Pair(h * turn.cover, w * turn.cover) else Pair(w * turn.cover, h * turn.cover)
    }

    @Test
    fun aPortraitPhoneCropsTheSidesAsBefore() {
        val turn = Fit.preview(400f, 800f, 1280, 720, sensor = 90, rotation = 0)
        assertEquals(0f, turn.degrees, 0f)
        assertEquals(1.125f, turn.scaleX * turn.cover, 0.001f)
        assertEquals(1f, turn.scaleY * turn.cover, 0.001f)
    }

    @Test
    fun turnedTheFrameTurnsBack() {
        assertEquals(-90f, Fit.preview(800f, 400f, 1280, 720, 90, 1).degrees, 0f)
        assertEquals(-180f, Fit.preview(400f, 800f, 1280, 720, 90, 2).degrees, 0f)
        assertEquals(-270f, Fit.preview(800f, 400f, 1280, 720, 90, 3).degrees, 0f)
    }

    @Test
    fun theFrameIsNeverStretchedAndAlwaysFills() {
        val views = listOf(400f to 800f, 800f to 400f, 1000f to 1000f, 1600f to 900f, 300f to 900f)
        for ((viewW, viewH) in views) for (sensor in listOf(0, 90, 180, 270)) for (rotation in 0..3) {
            val turn = Fit.preview(viewW, viewH, 1280, 720, sensor, rotation)
            val (w, h) = shown(viewW to viewH, turn)
            val wide = (sensor / 90 + rotation) % 2 == 0
            val wanted = if (wide) 1280f / 720 else 720f / 1280
            val case = "view ${viewW}x$viewH, sensor $sensor, rotation $rotation"
            assertEquals(case, wanted, w / h, 0.001f)
            assertTrue(case, w >= viewW - 0.01f && h >= viewH - 0.01f)
            assertTrue(case, kotlin.math.abs(w - viewW) < 0.01f || kotlin.math.abs(h - viewH) < 0.01f)
        }
    }
}
