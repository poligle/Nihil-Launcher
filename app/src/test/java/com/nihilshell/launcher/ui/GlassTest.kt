package com.nihilshell.launcher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassTest {
    private fun channels(c: Int) = listOf((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)

    @Test
    fun theBrightestDotComesThroughAtNineHundredths() {
        val white = channels(throughGlass(0xFFFFFFFF.toInt(), 1f))
        assertTrue(white.all { it <= 0.09 * 255 })
        assertEquals(22, white.max())
        assertEquals(0xFF, (throughGlass(0xFFFFFFFF.toInt(), 1f) ushr 24))
    }

    @Test
    fun itsHueIsKept() {
        val (r, g, b) = channels(throughGlass(0xFFF0A050.toInt(), 1f))
        assertEquals(22, r)
        assertEquals(15, g)
        assertEquals(7, b)
    }

    @Test
    fun whatIsDarkAlreadyPasses() {
        assertEquals(0xFF141414.toInt(), throughGlass(0xFF141414.toInt(), 1f))
        assertEquals(0xFF000000.toInt(), throughGlass(0xFF000000.toInt(), 1f))
    }

    @Test
    fun theScrimComesFirst() {
        assertEquals(listOf(20, 20, 20), channels(throughGlass(0xFF333333.toInt(), 0.4f)))
        assertEquals(22, channels(throughGlass(0xFFFFFFFF.toInt(), 0.4f)).max())
    }

    @Test
    fun theLineStaysWhereNoWallpaperIsBehind() {
        // Over the wallpaper the glass's edge is its line; with nothing behind, the line stays.
        assertTrue(!lined(1, Nihil.LINE, wallpaper = true))
        assertTrue(lined(1, Nihil.LINE, wallpaper = false))
        // A line that says something is drawn either way, and nothing is drawn for no line.
        assertTrue(lined(1, Nihil.SIGNAL, wallpaper = true))
        assertTrue(lined(2, Nihil.INK, wallpaper = true))
        assertTrue(!lined(0, Nihil.LINE, wallpaper = false))
        assertTrue(!lined(1, 0, wallpaper = false))
    }
}
