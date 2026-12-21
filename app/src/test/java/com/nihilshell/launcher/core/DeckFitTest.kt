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

    private fun sp(scale: Float): (Float) -> Float = { it * scale }

    /** The music's card and the volume's beside it, inside their padding: the width of each, and their height. */
    private class Cards(val music: Float, val volume: Float, val height: Float)

    private fun cards(screen: Screen, scale: Float): Cards {
        val rail = DeckFit.rail(screen.width, screen.height)
        val edges = DeckFit.edges(rail, full = false)
        val across = screen.width - edges.left - edges.right - (if (rail) DeckFit.RAIL else 0) - DeckFit.GAP
        return Cards(across * 3 / 4.4f - 2 * DeckFit.SIDE, across * 1.4f / 4.4f - 2 * DeckFit.SIDE, pages(screen, scale, rail) - 2 * DeckFit.END)
    }

    private val landscape get() = screens.filter { it.landscape }

    @Test
    fun theCoverIsWholeDotsAndNeverSmall() {
        for (screen in landscape) for (scale in scales) {
            val cards = cards(screen, scale)
            val music = DeckFit.music(cards.music, cards.height, sp(scale))
            val case = "${screen.name} at $scale"
            assertEquals(case, 0, music.cover % DeckFit.PITCH)
            assertTrue(case, music.cover >= DeckFit.LEAST_COVER)
            assertTrue(case, music.cover <= cards.music)
        }
    }

    @Test
    fun aPhoneLyingDownIsTheDashboard() {
        for (screen in landscape) for (scale in scales) {
            val cards = cards(screen, scale)
            val music = DeckFit.music(cards.music, cards.height, sp(scale))
            val case = "${screen.name} at $scale"
            assertEquals(case, cards.height >= DeckFit.TALL, music.stacked)
            if (!music.stacked) {
                // The keys fit beside the cover, and the cover is no taller than the card.
                assertTrue(case, music.cover + DeckFit.GAP + music.keys.width <= cards.music)
                assertTrue(case, music.cover <= cards.height)
            }
        }
        val small = cards(screens[0], 1f)
        val music = DeckFit.music(small.music, small.height, sp(1f))
        assertFalse(music.stacked)
        // Where it was 104, and now as big as the card lets it be beside keys 16 apart.
        assertEquals(128, music.cover)
        assertTrue(DeckFit.music(cards(screens[1], 1f).music, cards(screens[1], 1f).height, sp(1f)).cover >= 220)
    }

    @Test
    fun allOfItFitsWithoutScrollingButWithTheLargestText() {
        for (screen in landscape) for (scale in scales) {
            val cards = cards(screen, scale)
            val music = DeckFit.music(cards.music, cards.height, sp(scale))
            val case = "${screen.name} at $scale"
            val scrolls = screen == screens[0] && scale == 2f
            assertEquals(case, scrolls, music.block > cards.height)
        }
    }

    @Test
    fun largeTextTakesOneLineOfTitle() {
        assertEquals(2, DeckFit.music(330f, 196f, sp(1f)).titleLines)
        assertEquals(2, DeckFit.music(330f, 196f, sp(1.3f)).titleLines)
        assertEquals(1, DeckFit.music(330f, 196f, sp(2f)).titleLines)
    }

    @Test
    fun aTallCardPutsTheCoverAboveAsBigAsThereIsRoom() {
        for (screen in landscape) for (scale in scales) {
            val cards = cards(screen, scale)
            val music = DeckFit.music(cards.music, cards.height, sp(scale))
            if (!music.stacked) continue
            val case = "${screen.name} at $scale"
            assertTrue(case, music.block <= cards.height)
            // It stops only at the card's height, its width, or 640.
            assertTrue(case, music.block + DeckFit.PITCH > cards.height || music.cover + DeckFit.PITCH > minOf(cards.music, 640f))
        }
        val tablet = cards(screens[2], 1f)
        assertTrue(DeckFit.music(tablet.music, tablet.height, sp(1f)).stacked)
    }

    @Test
    fun theVolumeFitsBesideTheMusic() {
        for (screen in landscape) for (scale in scales) {
            val cards = cards(screen, scale)
            val music = DeckFit.music(cards.music, cards.height, sp(scale))
            val volume = DeckFit.volume(cards.volume, music.block, music.stacked, sp(scale))
            val case = "${screen.name} at $scale"
            // "100%" across.
            assertTrue(case, 3 * volume.figure * scale * 0.6f + 6 + 11 * scale * 0.612f <= cards.volume + 0.01f)
            assertTrue(case, DeckFit.leds(volume.leds) <= cards.volume)
            assertTrue(case, 2 * volume.keys.skip + volume.keys.gap <= cards.volume)
            // Its title, figure, LEDs and keys no taller than the music's block, unless at the smallest figure.
            val tall = 11 * scale * DeckFit.MONO + volume.figure * scale * DeckFit.DOTO + 12 + DeckFit.LED + 8 + volume.keys.skip
            assertTrue(case, volume.figure <= DeckFit.LARGE && (tall <= music.block + 0.01f || volume.figure <= DeckFit.TITLE))
        }
        // The small phone's figure is nearly the large one, and the tablet's the large one.
        val small = cards(screens[0], 1f)
        val music = DeckFit.music(small.music, small.height, sp(1f))
        assertTrue(DeckFit.volume(small.volume, music.block, music.stacked, sp(1f)).figure > 48f)
        val tablet = cards(screens[2], 1f)
        val tall = DeckFit.music(tablet.music, tablet.height, sp(1f))
        assertEquals(DeckFit.LARGE, DeckFit.volume(tablet.volume, tall.block, tall.stacked, sp(1f)).figure, 0f)
    }

    private val upright get() = screens.filter { !it.landscape }

    /** Upright: the music's card over the volume's strip, both as wide as the pages; the music's inside, and the strip's width inside. */
    private class Column(val width: Float, val music: Float, val strip: DeckFit.Volume)

    private fun column(screen: Screen, scale: Float): Column {
        val edges = DeckFit.edges(rail = false, full = false)
        val width = screen.width - edges.left - edges.right - 2 * DeckFit.SIDE
        val strip = DeckFit.strip(width, sp(scale))
        val stripTall = 2 * DeckFit.END + maxOf(48f, 11 * scale * DeckFit.MONO + strip.figure * scale * DeckFit.DOTO)
        return Column(width, pages(screen, scale, rail = false) - DeckFit.GAP - stripTall - 2 * DeckFit.END, strip)
    }

    @Test
    fun uprightTheCoverFillsTheCardAcross() {
        for (screen in upright) for (scale in scales) {
            val column = column(screen, scale)
            val music = DeckFit.music(column.width, column.music, sp(scale))
            val case = "${screen.name} at $scale"
            assertTrue(case, music.stacked)
            assertEquals(case, 0, music.cover % DeckFit.PITCH)
            assertTrue(case, music.block <= column.music)
            // As wide as the card, up to 640, unless the card's height stops it first.
            assertTrue(case, music.cover + DeckFit.PITCH > minOf(column.width, 640f) || music.block + DeckFit.PITCH > column.music)
        }
        // The card is filled, not half empty above and below.
        for (screen in upright) {
            val column = column(screen, 1f)
            assertTrue(screen.name, DeckFit.music(column.width, column.music, sp(1f)).block >= 0.8f * column.music)
        }
    }

    @Test
    fun uprightTheVolumeIsAStripUnderTheMusic() {
        for (screen in upright) for (scale in scales) {
            val column = column(screen, scale)
            val strip = column.strip
            val case = "${screen.name} at $scale"
            assertEquals(case, 16, strip.leds)
            val figure = 3 * strip.figure * scale * 0.6f + 6 + 11 * scale * 0.612f
            assertTrue(case, figure + DeckFit.GAP + DeckFit.leds(strip.leds) + 24 + 2 * strip.keys.skip + strip.keys.gap <= column.width + 0.01f)
        }
        // Narrow, ten LEDs.
        assertEquals(10, DeckFit.strip(320f, sp(1f)).leds)
    }

    @Test
    fun theAppsTakeTheColumnsTheirPanelHas() {
        // Lying down, three fifths of the pages for the apps and two for the sites; upright, all of it for each.
        fun panels(screen: Screen): Pair<Float, Float> {
            val rail = DeckFit.rail(screen.width, screen.height)
            val edges = DeckFit.edges(rail, full = false)
            val across = screen.width - edges.left - edges.right - (if (rail) DeckFit.RAIL else 0)
            return if (rail) Pair((across - DeckFit.GAP) * 3 / 5 - 32, (across - DeckFit.GAP) * 2 / 5 - 32) else Pair(across - 32, across - 32)
        }
        val apps = screens.map { DeckFit.columns(panels(it).first, 1f, least = 3, most = 10) }
        assertEquals(listOf(4, 6, 9, 7, 10), apps)
        val sites = screens.map { DeckFit.columns(panels(it).second, 1f, least = 2, most = 6) }
        assertEquals(listOf(2, 4, 6, 6, 6), sites)
        for (screen in screens) for (scale in scales) {
            val (appsWide, sitesWide) = panels(screen)
            val case = "${screen.name} at $scale"
            // Every cell at least 72 across and its text's share wider, but at the fewest columns, which large text lowers.
            val apps = DeckFit.columns(appsWide, scale, least = 3, most = 10)
            assertTrue(case, appsWide / apps >= 72 * scale || apps <= 3)
            val sites = DeckFit.columns(sitesWide, scale, least = 2, most = 6)
            assertTrue(case, sites >= 1 && (sitesWide / sites >= 72 * scale || sites <= 2))
        }
    }

    @Test
    fun aSmallPhoneShowsTwoWholeRowsOfApps() {
        val rows = pages(screens[0], 1f, rail = true) - DeckFit.END - 4 - 11 * DeckFit.MONO
        val cell = DeckFit.cell(rows)
        assertTrue(cell < 104)
        assertTrue(2 * cell <= rows)
        // A tile at its least: 14 over a 46 icon, 10, and its name.
        assertTrue(cell >= 14 + 46 + 10 + 11 * DeckFit.MONO)
        assertEquals(104, DeckFit.cell(pages(screens[1], 1f, rail = true) - DeckFit.END - 4 - 11 * DeckFit.MONO))
        assertEquals(104, DeckFit.cell(-1f))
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
