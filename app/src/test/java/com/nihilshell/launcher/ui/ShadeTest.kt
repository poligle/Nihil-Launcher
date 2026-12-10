package com.nihilshell.launcher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ShadeTest {
    private fun linear(channel: Int): Double {
        val c = channel / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(grey: Double) = linear(grey.toInt().coerceIn(0, 255))

    private fun contrast(a: Int, b: Double): Double {
        val la = luminance(a.toDouble())
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    /** The brightest a wallpaper can be, white, under the whole scrim. */
    private val underScrim = 255.0 * (1 - (Nihil.SCRIM ushr 24) / 255.0)

    @Test
    fun theFavouritesReadOnAWhiteWallpaperWithNoShadow() {
        val ink = Nihil.INK and 0xFF
        assertEquals(5.13, contrast(ink, underScrim), 0.005)
        assertTrue(contrast(ink, underScrim) >= 4.5)
    }

    @Test
    fun theLineWithNoFavouritesIsInkBecauseDimWouldNotRead() {
        assertTrue(contrast(Nihil.DIM and 0xFF, underScrim) < 4.5)
    }
}
