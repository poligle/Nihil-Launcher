package com.nihilshell.launcher.core

import org.junit.Assert.assertEquals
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
}
