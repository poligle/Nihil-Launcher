package com.nihilshell.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeckFitTest {
    /** A screen the deck runs on, in dp, with the bars a phone or a tablet has at its top and bottom. */
    private class Screen(val name: String, val width: Float, val height: Float, val top: Float, val bottom: Float) {
        val landscape get() = width > height
    }

    private val screens = listOf(
        Screen("small phone", 640f, 360f, 24f, 16f),
        Screen("large phone", 915f, 412f, 24f, 16f),
        Screen("tablet", 1280f, 800f, 24f, 20f),
        Screen("small tablet upright", 600f, 960f, 24f, 20f),
        Screen("tablet upright", 800f, 1280f, 24f, 20f),
    )

    private val scales = listOf(1f, 1.3f, 2f)

    /** The header as it's drawn: the name at 22 over its state at 11, or the keys, 48, if taller. */
    private fun header(scale: Float) = maxOf(48f, 22f * scale * 1.276f + 2f + 11f * scale * 1.481f)

    /** How tall the pages are, between the header and the dots or the foot. */
    private fun pages(screen: Screen, scale: Float, rail: Boolean): Float {
        val edges = DeckFit.edges(rail, full = false)
        val dots = if (rail) 0f else 48f
        return screen.height - screen.top - screen.bottom - edges.top - edges.bottom - header(scale) - DeckFit.UNDER_HEADER - dots
    }

    @Test
    fun theDotsStandOnARailOnlyInLandscape() {
        for (screen in screens) assertEquals(screen.name, screen.landscape, DeckFit.rail(screen.width, screen.height))
        assertFalse(DeckFit.rail(800f, 800f))
    }

    @Test
    fun aPhoneInLandscapeGetsTheRowOfDotsBack() {
        // As it was: 14 above the header, 10 under it, the dots' row and 8 under them.
        fun before(screen: Screen, scale: Float) = screen.height - screen.top - screen.bottom - 14f - header(scale) - 10f - 48f - 8f
        for (screen in screens.filter { it.landscape }) for (scale in scales) {
            val gained = pages(screen, scale, rail = true) - before(screen, scale)
            assertEquals("${screen.name} at $scale", 36f, gained, 0.01f)
        }
        assertTrue(pages(screens[0], 1f, rail = true) >= 220f)
    }

    @Test
    fun theEdgesKeepTheScale() {
        val rail = DeckFit.edges(rail = true, full = false)
        assertEquals(8, rail.left)
        assertEquals(24, rail.right)
        assertEquals(rail.top, rail.bottom)
        val upright = DeckFit.edges(rail = false, full = false)
        assertEquals(upright.left, upright.right)
        assertEquals(24, upright.left)
        // The cards start past the rail, further in than upright.
        assertEquals(56, rail.left + DeckFit.RAIL)
        val full = DeckFit.edges(rail = true, full = true)
        assertEquals(listOf(8, 8, 8, 8), listOf(full.left, full.top, full.right, full.bottom))
    }
}
