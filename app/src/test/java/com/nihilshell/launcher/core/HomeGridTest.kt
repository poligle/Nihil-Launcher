package com.nihilshell.launcher.core

import com.nihilshell.launcher.core.HomeGrid.Box
import com.nihilshell.launcher.core.HomeGrid.Card
import com.nihilshell.launcher.core.HomeGrid.Desk
import com.nihilshell.launcher.core.HomeGrid.Edge
import com.nihilshell.launcher.core.HomeGrid.Place
import com.nihilshell.launcher.core.HomeGrid.Way
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGridTest {
    // The sizes NEW.md asks for, with the bars the deck's mock-ups assume: 24 dp of status bar, 16 of
    // gesture bar on a phone and 20 on a tablet, the gesture bar at the foot in both orientations.
    private fun desk(w: Float, h: Float, font: Float = 1f, top: Float = 24f, bottom: Float = if (minOf(w, h) >= 600) 20f else 16f) =
        HomeGrid.desk(w, h, HomeGrid.frame(0f, top, 0f, bottom), font)

    @Test
    fun columnsByWidthAndText() {
        val sizes = listOf(360f to 640f, 412f to 915f, 600f to 960f, 800f to 1280f)
        val want = mapOf(
            // portrait at 1.0, 1.3, 2.0; then landscape at the same
            360f to listOf(4, 4, 4, 6, 4, 4),
            412f to listOf(4, 4, 4, 8, 6, 6),
            600f to listOf(6, 4, 4, 8, 6, 6),
            800f to listOf(8, 6, 4, 8, 8, 8),
        )
        for ((w, h) in sizes) {
            val got = listOf(1f, 1.3f, 2f).map { desk(w, h, it).columns } + listOf(1f, 1.3f, 2f).map { desk(h, w, it).columns }
            assertEquals("$w × $h", want[w], got)
        }
    }

    @Test
    fun columnsAreNeverNarrowerThanAPhoneAllows() {
        for (w in listOf(320f, 360f, 412f, 480f, 600f, 640f, 800f, 915f, 960f, 1280f)) {
            for (font in listOf(1f, 1.15f, 1.3f, 1.5f, 1.8f, 2f)) {
                val d = desk(w, 700f, font)
                // 320 wide, the least Android has: 58 a column; from 360 on, 68 or more.
                assertTrue("$w at $font: ${d.column}", d.column >= if (w < 360f) 56f else 68f)
                // Wider only as the text is: a tablet at 1.5 has 4 columns of 178, as 119 at 1.0.
                assertTrue("$w at $font: ${d.column}", d.column <= 150f * font.coerceIn(1f, 1.5f))
            }
        }
    }

    @Test
    fun deskInsideTheFrameAsTheHomeIsToday() {
        // 412 × 915: 6 at each side, 14 inside them; 24 + 14 over the grid, 22 + 16 under it.
        val d = desk(412f, 915f)
        assertEquals(4, d.columns)
        assertEquals(372f, d.width, 0.01f)
        assertEquals(81f, d.column, 0.01f)
        assertEquals(915 - 24 - 16 - 14 - 22, d.height)
        // The frame keeps 24 at the top with the status bar hidden, as bandTop does; a taller bar takes more.
        assertEquals(d.height, desk(412f, 915f, top = 0f).height)
        assertEquals(d.height - 24, desk(412f, 915f, top = 48f).height)
    }

    @Test
    fun spanIsTheNearestWholeColumns() {
        val d = desk(412f, 915f)
        assertEquals(4, HomeGrid.span(372f, d))
        assertEquals(2, HomeGrid.span(178f, d))
        assertEquals(1, HomeGrid.span(10f, d))
        assertEquals(4, HomeGrid.span(5000f, d))
        assertEquals(372f, HomeGrid.width(4, d), 0.01f)
    }

    private val small = Desk(4, 80f, 600)

    @Test
    fun aPlaceOnTheGridClearOfTheOthers() {
        assertEquals(Box(0, 8, 2, 100), HomeGrid.room(2, 100, 0, 5, emptyList(), small))
        val taken = listOf(Box(0, 0, 2, 200))
        val at = HomeGrid.room(2, 100, 0, 0, taken, small)!!
        assertTrue(HomeGrid.clear(at, taken))
        // The nearest: beside it, in the next free columns, before under it.
        assertEquals(Box(2, 0, 2, 100), at)
        // Within the page however far it's asked, and up against its foot.
        assertEquals(Box(2, 500, 2, 100), HomeGrid.room(2, 100, 9, 5000, emptyList(), small))
        // Wider or taller than the page, nowhere.
        assertNull(HomeGrid.room(5, 100, 0, 0, emptyList(), small))
        assertNull(HomeGrid.room(1, 601, 0, 0, emptyList(), small))
    }

    @Test
    fun theGridCountsFromTheNearerEdge() {
        // A page 597 tall: a box 100 tall goes down to 497, up against the foot, which isn't on the grid from the top.
        val odd = Desk(4, 80f, 597)
        assertEquals(497, HomeGrid.room(1, 100, 0, 495, emptyList(), odd)!!.y)
        assertEquals(489, HomeGrid.room(1, 100, 0, 490, emptyList(), odd)!!.y)
        assertEquals(16, HomeGrid.room(1, 100, 0, 13, emptyList(), odd)!!.y)
        assertEquals(8, HomeGrid.grid(11, 497, Math::floor))
    }

    @Test
    fun allOfThePageIsLookedAt() {
        // Notes of 1 × 120 down the first three columns: room only in the last.
        val notes = (0 until 3).flatMap { x -> (0 until 4).map { Box(x, it * 136, 1, 120) } }
        val at = HomeGrid.room(1, 120, 0, 0, notes, small)!!
        assertEquals(3, at.x)
        val full = notes + (0 until 4).map { Box(3, it * 136, 1, 120) }
        assertNull(HomeGrid.room(1, 120, 0, 0, full, small))
        // A smaller one still fits at the foot.
        assertNotNull(HomeGrid.room(1, 40, 0, 600, full, small))
    }

    @Test
    fun besideRightLeftUnderOver() {
        val note = Box(0, 0, 2, 160)
        assertEquals(Box(2, 0, 2, 160), HomeGrid.beside(note, 2, 160, emptyList(), small))
        assertEquals(Box(0, 176, 2, 160), HomeGrid.beside(note, 2, 160, listOf(Box(2, 0, 2, 100)), small))
        val right = Box(2, 0, 2, 160)
        assertEquals(Box(0, 0, 2, 160), HomeGrid.beside(right, 2, 160, emptyList(), small))
        assertNull(HomeGrid.beside(note, 2, 160, listOf(Box(2, 0, 2, 600), Box(0, 176, 2, 424)), small))
    }

    @Test
    fun stretchedStopsShortOfTheEdgeAndTheOthers() {
        val photo = Box(0, 0, 2, 248)
        // Within the page.
        assertEquals(HomeGrid.Stretch(4, 600, true), HomeGrid.stretched(photo, Edge.TOP, 1, 120, 9, 5000, emptyList(), small))
        assertEquals(HomeGrid.Stretch(1, 120, false), HomeGrid.stretched(photo, Edge.TOP, 1, 120, -9, -5000, emptyList(), small))
        // On the grid, and not stopped short of where it could go.
        assertEquals(HomeGrid.Stretch(3, 296, false), HomeGrid.stretched(photo, Edge.TOP, 1, 120, 1, 53, emptyList(), small))
        // One under it: the height gives way, as the width is free.
        val under = listOf(Box(0, 400, 2, 100))
        assertEquals(HomeGrid.Stretch(3, 384, true), HomeGrid.stretched(photo, Edge.TOP, 1, 120, 1, 300, under, small))
        // One right of it: the width gives way.
        val beside = listOf(Box(3, 0, 1, 600))
        assertEquals(HomeGrid.Stretch(3, 344, false), HomeGrid.stretched(photo, Edge.TOP, 1, 120, 2, 100, beside, small))
    }

    @Test
    fun keptByTheFootItGrowsUp() {
        // A list at the foot, 200 tall: its corner is at the top right, and the finger going up grows it to the card over it.
        val list = Box(0, 400, 4, 200)
        val card = listOf(Box(0, 0, 4, 216))
        val s = HomeGrid.stretched(list, Edge.BOTTOM, 1, 120, 0, -500, card, small)
        assertEquals(HomeGrid.Stretch(4, 600 - 216 - 16, true), s)
        // Down a little: shorter, the foot where it was, and no longer reaching the card.
        val t = HomeGrid.stretched(list, Edge.BOTTOM, 1, 120, 0, 50, card, small)
        assertEquals(HomeGrid.Stretch(4, 144, false), t)
    }

    @Test
    fun widenedTakesTheColumnsItsHeightAllows() {
        // The music: 160 tall at 4 columns, taller when narrower, as its text wraps.
        val tall = { w: Int -> if (w >= 3) 160 else 224 }
        val music = Box(0, 0, 3, 160)
        assertEquals(Box(0, 0, 4, 160), HomeGrid.widened(music, Edge.TOP, 2, 1, tall, emptyList(), small))
        assertEquals(Box(0, 0, 2, 224), HomeGrid.widened(music, Edge.TOP, 2, -1, tall, emptyList(), small))
        // Narrower would make it run into the one under it: it stays.
        assertEquals(music, HomeGrid.widened(music, Edge.TOP, 2, -1, tall, listOf(Box(0, 200, 4, 100)), small))
        // Kept by the foot, it grows up.
        val foot = Box(0, 440, 3, 160)
        assertEquals(Box(0, 376, 2, 224), HomeGrid.widened(foot, Edge.BOTTOM, 2, -1, tall, emptyList(), small))
    }

    @Test
    fun keptByTheNearestEdgeAndPutBackByIt() {
        val d = Desk(4, 81f, 819)
        assertEquals(Place(0, 0, Edge.TOP), HomeGrid.anchor(Box(0, 0, 4, 216), d.height))
        assertEquals(Place(0, 0, Edge.BOTTOM), HomeGrid.anchor(Box(0, 619, 4, 200), d.height))
        assertEquals(Place(2, 100, Edge.BOTTOM), HomeGrid.anchor(Box(2, 519, 2, 200), d.height))
        // Level, by the top.
        assertEquals(Place(0, 300, Edge.TOP), HomeGrid.anchor(Box(0, 300, 1, 219), d.height))
        for (b in listOf(Box(0, 0, 4, 216), Box(0, 619, 4, 200), Box(2, 519, 2, 200))) {
            val s = HomeGrid.spot(HomeGrid.anchor(b, d.height), b.w, b.h, d)
            assertEquals(HomeGrid.Spot(b.x, b.y, false), s)
        }
        // On a page shorter by the status bar: what's kept by the foot stays at the foot.
        val shorter = Desk(4, 81f, 795)
        assertEquals(HomeGrid.Spot(0, 595, false), HomeGrid.spot(Place(0, 0, Edge.BOTTOM), 4, 200, shorter))
        // Past the foot, pushed in.
        assertEquals(HomeGrid.Spot(0, 395, true), HomeGrid.spot(Place(0, 600, Edge.TOP), 4, 400, shorter))
    }

    @Test
    fun columnsFromTheTopOrFromTheFoot() {
        val taken = listOf(Box(0, 0, 4, 216))
        assertEquals(Box(0, 232, 2, 100), HomeGrid.column(2, 100, taken, small))
        assertEquals(Box(0, 500, 2, 100), HomeGrid.column(2, 100, taken, small, Edge.BOTTOM))
        // Full under the card in the first columns: the next ones.
        assertEquals(Box(2, 232, 2, 100), HomeGrid.column(2, 100, taken + Box(0, 232, 2, 368), small))
        assertNull(HomeGrid.column(4, 400, taken, small))
    }

    @Test
    fun aStepWithoutDragging() {
        val others = listOf(Box(0, 0, 4, 216))
        val note = Box(0, 300, 2, 120)
        assertEquals(Box(1, 300, 2, 120), HomeGrid.step(note, Way.RIGHT, others, small))
        assertEquals(Box(2, 300, 2, 120), HomeGrid.step(note.copy(x = 1), Way.RIGHT, others, small))
        assertNull(HomeGrid.step(note.copy(x = 2), Way.RIGHT, others, small))
        assertNull(HomeGrid.step(note, Way.LEFT, others, small))
        // 48 in the open, down or up; then up to just under the card.
        assertEquals(Box(0, 348, 2, 120), HomeGrid.step(note, Way.DOWN, others, small))
        assertEquals(Box(0, 252, 2, 120), HomeGrid.step(note, Way.UP, others, small))
        assertEquals(Box(0, 232, 2, 120), HomeGrid.step(note.copy(y = 252), Way.UP, others, small))
        // Under the card already, up goes past it to the top only if there's room: there isn't.
        assertNull(HomeGrid.step(note.copy(y = 232), Way.UP, others, small))
        // At the foot, down is nowhere.
        assertNull(HomeGrid.step(note.copy(y = 480), Way.DOWN, others, small))
        // Up against one in the way first, then past it when there's room beyond it.
        val tall = Desk(4, 80f, 1000)
        val over = listOf(Box(0, 136, 2, 100))
        assertEquals(Box(0, 252, 2, 120), HomeGrid.step(Box(0, 300, 2, 120), Way.UP, over, tall))
        assertEquals(Box(0, 0, 2, 120), HomeGrid.step(Box(0, 252, 2, 120), Way.UP, over, tall))
    }

    // The first page as it is today: the card at the top, and the favourites from under it to the foot.
    private fun today(card: Int, columns: Int = 4) = listOf(
        Card("clock", columns, card, Place(0, 0, Edge.TOP)),
        Card("apps", columns, 0, Place(0, 0, Edge.BOTTOM), fill = true, least = 120),
    )

    @Test
    fun theFavouritesReachTheCardOnEverySize() {
        for ((w, h) in listOf(360f to 640f, 412f to 915f, 600f to 960f, 800f to 1280f)) {
            for (top in listOf(0f, 24f, 48f)) {
                val d = desk(w, h, top = top)
                val l = HomeGrid.layout(today(232, d.columns), d)
                val apps = l.laid.getValue("apps").box
                assertEquals("$w $top", Box(0, 232 + 16, d.columns, d.height - 248), apps)
                assertEquals(d.height, l.height)
            }
        }
    }

    @Test
    fun withLargeTextTheCardTakesWhatTheFavouritesGiveUp() {
        val d = desk(360f, 640f, 2f)
        val l = HomeGrid.layout(today(360), d)
        assertEquals(Box(0, 376, 4, d.height - 376), l.laid.getValue("apps").box)
        // So tall that the favourites can't keep their least: they go under it, and the page scrolls.
        val m = HomeGrid.layout(today(d.height - 100), d)
        assertTrue(m.laid.getValue("apps").below)
        assertEquals(d.height - 100 + 16 + 120, m.height)
    }

    @Test
    fun oneThatRunsIntoAnotherGivesUpHeightFirst() {
        val d = Desk(4, 81f, 600)
        val cards = listOf(
            Card("clock", 4, 216, Place(0, 0, Edge.TOP)),
            Card("note", 4, 300, Place(0, 0, Edge.BOTTOM), least = 120, gives = true),
        )
        // 216 + 16 + 300 = 532: fits.
        assertEquals(Box(0, 300, 4, 300), HomeGrid.layout(cards, d).laid.getValue("note").box)
        // On a page 100 shorter, the note gives up 32 and stays at the foot.
        val shorter = d.copy(height = 500)
        assertEquals(Box(0, 232, 4, 268), HomeGrid.layout(cards, shorter).laid.getValue("note").box)
        // One that can't give goes to the nearest place free, or under everything.
        val stiff = cards.map { it.copy(gives = false) }
        val l = HomeGrid.layout(stiff, shorter)
        assertTrue(l.laid.getValue("note").below)
        assertEquals(Box(0, 232, 4, 300), l.laid.getValue("note").box)
        assertEquals(532, l.height)
    }

    @Test
    fun thoseWithNoPlaceGoDownTheColumnsAroundThoseWithOne() {
        val d = Desk(4, 81f, 819)
        val cards = today(232) + listOf(
            Card("weather", 4, 216, null),
            Card("note", 2, 176, null),
            Card("note-2", 2, 176, null),
        )
        val l = HomeGrid.layout(cards, d)
        assertEquals(Box(0, 248, 4, 216), l.laid.getValue("weather").box)
        assertEquals(Box(0, 480, 2, 176), l.laid.getValue("note").box)
        assertEquals(Box(2, 480, 2, 176), l.laid.getValue("note-2").box)
        // The favourites take what's left under them, down to their least.
        assertEquals(Box(0, 672, 4, 147), l.laid.getValue("apps").box)
        val boxes = l.laid.values.map { it.box }
        boxes.forEachIndexed { i, b -> assertTrue(HomeGrid.clear(b, boxes.filterIndexed { j, _ -> j != i })) }
        // One more with no room: it goes under everything and the page grows; the favourites keep what's left.
        val more = HomeGrid.layout(cards + Card("photo", 4, 160, null), d)
        assertTrue(more.laid.getValue("photo").below)
        assertEquals(Box(0, 672, 4, 147), more.laid.getValue("apps").box)
        assertEquals(819 + 16 + 160, more.height)
    }

    @Test
    fun turnedLandscapeTheSameThingsGoSideBySide() {
        // 915 × 412 has 8 columns: the card and the favourites, 4 each, as LauncherActivity has them today.
        val d = desk(915f, 412f)
        assertEquals(8, d.columns)
        val cards = listOf(
            Card("clock", 4, 216, null),
            Card("apps", 4, 0, null, fill = true, least = 120, from = Edge.BOTTOM),
        )
        val l = HomeGrid.layout(cards, d)
        assertEquals(Box(0, 0, 4, 216), l.laid.getValue("clock").box)
        // Under the card there are 104 dp, less than the favourites' least: beside it, from the foot all the way up.
        assertEquals(336, d.height)
        assertEquals(Box(4, 0, 4, 336), l.laid.getValue("apps").box)
        // Too short under the card for the favourites' least: beside it, all the way up.
        val low = desk(640f, 360f)
        val m = HomeGrid.layout(listOf(Card("clock", 3, 216, null), Card("apps", 3, 0, null, fill = true, least = 120, from = Edge.BOTTOM)), low)
        assertEquals(6, low.columns)
        assertEquals(Box(3, 0, 3, low.height), m.laid.getValue("apps").box)
    }

    @Test
    fun noneOverAnotherOnAnyPageSize() {
        val things = listOf(
            Card("clock", 4, 232, Place(0, 0, Edge.TOP)),
            Card("weather", 4, 216, null),
            Card("calendar", 4, 360, null, least = 280, gives = true),
            Card("media", 3, 160, Place(1, 0, Edge.BOTTOM)),
            Card("note", 2, 176, Place(0, 300, Edge.TOP), least = 120, gives = true),
            Card("apps", 4, 0, Place(0, 0, Edge.BOTTOM), fill = true, least = 120),
        )
        for ((w, h) in listOf(360f to 640f, 412f to 915f, 600f to 960f, 800f to 1280f)) {
            for (font in listOf(1f, 1.3f, 2f)) {
                for (d in listOf(desk(w, h, font), desk(h, w, font))) {
                    val fitted = things.map { it.copy(w = minOf(it.w, d.columns)) }
                    val l = HomeGrid.layout(fitted, d)
                    val boxes = l.laid.values.map { it.box }
                    boxes.forEachIndexed { i, b ->
                        assertTrue("$w×$h $font ${d.columns}: $b", HomeGrid.clear(b, boxes.filterIndexed { j, _ -> j != i }))
                        assertTrue(b.x >= 0 && b.right <= d.columns && b.y >= 0 && b.bottom <= l.height)
                    }
                    assertEquals(fitted.size, l.laid.size)
                    assertFalse(l.laid.values.any { !it.below && it.box.bottom > d.height })
                }
            }
        }
    }
}
