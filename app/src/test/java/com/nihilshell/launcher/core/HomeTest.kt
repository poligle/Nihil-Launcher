package com.nihilshell.launcher.core

import com.nihilshell.launcher.core.Home.Size
import com.nihilshell.launcher.core.HomeGrid.Box
import com.nihilshell.launcher.core.HomeGrid.Edge
import com.nihilshell.launcher.core.HomeGrid.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTest {
    private val needs = object : Home.Needs {
        val natural = mapOf(
            "clock" to Size(372, 0), "apps" to Size(320, 224), "media" to Size(320, 0), "note" to Size(280, 176),
            "photo" to Size(320, 248), "weather" to Size(320, 0), "calendar" to Size(320, 376), "github" to Size(372, 0),
            "system" to Size(320, 0), "usage" to Size(372, 0), "tasks" to Size(320, 224), "deck" to Size(320, 0), "android" to Size(320, 160),
        )
        val tall = mapOf("clock" to 232, "media" to 160, "weather" to 216, "github" to 136, "system" to 152, "usage" to 176, "deck" to 176)

        override fun natural(kind: String) = natural.getValue(kind)
        override fun least(kind: String) = when (kind) {
            "clock", "media", "weather", "github", "system", "usage", "deck", "tasks" -> Size(2, 120)
            "calendar" -> Size(3, 280)
            "android" -> Size(1, 48)
            else -> Size(1, 120)
        }
        override fun tall(name: String, w: Int) = tall.getValue(Home.kindOf(name)) + if (w <= 2) 48 else 0
    }

    private fun desk(w: Float, h: Float, font: Float = 1f) =
        HomeGrid.desk(w, h, HomeGrid.frame(0f, 24f, 0f, if (minOf(w, h) >= 600) 20f else 16f), font)

    @Test
    fun namesAsTheDesktopsWidgets() {
        assertEquals("photo", Home.kindOf("photo-12"))
        assertEquals("apps", Home.kindOf("apps-2"))
        assertEquals("android", Home.kindOf("android-3"))
        assertEquals("clock-2", Home.kindOf("clock-2"))
        assertEquals("photo-1", Home.kindOf("photo-1"))
        assertTrue(Home.known("note-7") && Home.known("usage") && !Home.known("network") && !Home.known("clock-2"))
        assertEquals(listOf("apps", "apps-2", "apps-10"), Home.instances(listOf("clock", "apps-10", "apps", "note", "apps-2"), "apps"))
        assertEquals("note-2", Home.freeName("note", listOf("note", "note-3"), emptyList()))
        assertEquals("note-3", Home.freeName("note", listOf("note"), listOf("note-2")))
    }

    @Test
    fun theFileKeptToWhatMakesSense() {
        val text = """{"v":1,"on":["clock","apps","apps","weather","network","clock-2",3,"note-2"],
            "page":{"clock":0,"apps":0,"weather":1,"note-2":99},
            "at":{"clock":{"4":[0,0,"top"],"5":[0,0,"top"],"8":[0,0,"middle"],"8w":[0,0,"top"],"9w":[0,0,"top"]},"apps":{"4":[0,0,"bottom"]},"network":{"4":[0,0,"top"]}},
            "size":{"clock":{"4":[4,0]},"apps":{"4":[4,0],"6":[9,0]},"weather":{"4":[4,30]}},
            "opts":{"apps":{"keys":["a/.A#0","b/.B#0","a/.A#0"],"bad":{"x":1}},"note-2":{"text":"# Hi"},"weather":{"place":"Lugo","lat":43.01,"bad":[1]}}}"""
        val s = Home.read(text)!!
        assertEquals(listOf("clock", "apps", "weather", "note-2"), s.on)
        // A page past the most, or none, is the first: nothing kept disappears.
        assertEquals(mapOf("clock" to 0, "apps" to 0, "weather" to 1, "note-2" to 0), s.page)
        // Upright and wide apart: "8w" is 8 columns in a window wider than tall.
        assertEquals(mapOf(4 to Place(0, 0, Edge.TOP), 108 to Place(0, 0, Edge.TOP)), s.at["clock"])
        assertTrue(Home.write(s).contains("\"8w\":[0,0,\"top\"]"))
        assertNull(s.at["network"])
        assertEquals(mapOf(4 to Size(4, 0)), s.size["apps"])
        assertNull(s.size["weather"])
        assertEquals(listOf("a/.A#0", "b/.B#0"), Home.keys(s, "apps"))
        assertEquals(mapOf("place" to "Lugo", "lat" to 43.01), s.opts["weather"])
        assertNull(Home.read("not json"))
        assertNull(Home.read("[1,2]"))
        // Written and read again, the same.
        assertEquals(s, Home.read(Home.write(s)))
    }

    @Test
    fun theFirstTimeTheHomeAsItWas() {
        val s = Home.migrate(listOf("com.android.dialer/.Main#0", "web:https://example.org", "com.android.dialer/.Main#0"))
        assertEquals(listOf("clock", "apps"), s.on)
        assertEquals(1, Home.pages(s))
        assertEquals(listOf("com.android.dialer/.Main#0", "web:https://example.org"), Home.keys(s, "apps"))
        assertTrue(Home.keys(Home.migrate(null), "apps").isEmpty())
        assertNull(Home.migrate(null).opts["apps"])
    }

    @Test
    fun theFirstPageStartsAsTodayOnEverySize() {
        val s = Home.migrate(emptyList())
        for ((w, h) in listOf(360f to 640f, 412f to 915f, 600f to 960f, 800f to 1280f)) {
            for (font in listOf(1f, 1.3f, 2f)) {
                // Upright: the card at the top, 520 dp at most and in the middle; the favourites from under it to the foot.
                val up = desk(w, h, font)
                val p = Home.place(s, 0, up, wide = false, needs)
                val card = p.layout.laid.getValue("clock").box
                val apps = p.layout.laid.getValue("apps").box
                assertEquals(0, card.y)
                assertEquals(up.columns - card.right, card.x)
                // Not stretched across a tablet at 1.0; with large text, as wide as keeps it in the middle.
                if (font == 1f) assertTrue("$w $font", HomeGrid.width(card.w, up) <= 600f)
                assertEquals(Box(0, card.bottom + 16, up.columns, up.height - card.bottom - 16), apps)
                // Landscape: the card left, the favourites right, from the foot to the top.
                val side = desk(h, w, font)
                val q = Home.place(s, 0, side, wide = true, needs)
                val c2 = q.layout.laid.getValue("clock").box
                val a2 = q.layout.laid.getValue("apps").box
                assertEquals(0, c2.x)
                assertEquals(side.columns, a2.right)
                assertTrue("$h $font: $c2 $a2", c2.right <= a2.x)
                assertEquals(0, a2.y)
                assertFalse(q.layout.laid.values.any { it.below })
            }
        }
    }

    @Test
    fun uprightTheFirstPageIsWhereTheHomeWasBeforeItsPages() {
        // HomeView measured the card min(width, 560) wide with the frame and 14 inside it, in the middle,
        // and the favourites 16 in from the frame on the left and 24 on the right, down to 22 over it.
        val s = Home.migrate(listOf("a"))
        for ((w, h) in listOf(360f to 640f, 412f to 915f, 600f to 960f, 800f to 1280f)) {
            for (font in listOf(1f, 1.3f, 2f)) {
                val bottom = if (w >= 600) 20f else 16f
                val d = desk(w, h, font)
                val p = Home.place(s, 0, d, wide = false, needs)
                val c = p.layout.laid.getValue("clock").box
                val a = p.layout.laid.getValue("apps").box
                val header = minOf(w, 560f)
                val cardLeft = (w - header) / 2 + 6 + 14
                val box = HomeGrid.width(c.w, d)
                val card = minOf(box, Home.CARD_MOST)
                assertEquals("$w $font", cardLeft, 20 + c.x * d.pitch + (box - card) / 2, 0.01f)
                assertEquals("$w $font", header - 12 - 28, card, 0.01f)
                assertEquals(0, c.y)
                // The rows: 2 in from the list's box, 10 short of its right, to the foot of the grid.
                assertEquals("$w $font", 6f + 16, 20 + a.x * d.pitch + 2, 0.01f)
                assertEquals("$w $font", w - 6 - 24, 20 + a.x * d.pitch + HomeGrid.width(a.w, d) - 10, 0.01f)
                assertEquals(d.height, a.bottom)
                assertEquals(h - 24 - bottom - 14 - 22, d.height.toFloat(), 1f)
            }
        }
    }

    @Test
    fun keptAsTheShellsSettleOnlyWhatHadNoPlace() {
        val d = desk(412f, 915f)
        val s = Home.migrate(emptyList())
        val placed = Home.place(s, 0, d, wide = false, needs).state
        val kept = Home.settle(s, listOf("clock", "apps"), placed)
        assertEquals(placed.at, kept.at)
        assertEquals(placed.size, kept.size)
        // One placed meanwhile by hand keeps its place; one no longer on takes nothing.
        val moved = s.copy(at = mapOf("clock" to mapOf(4 to Place(0, 300, Edge.TOP))))
        assertEquals(Place(0, 300, Edge.TOP), Home.settle(moved, listOf("clock"), placed).at.getValue("clock").getValue(4))
        assertNull(Home.settle(s.copy(on = listOf("clock")), listOf("apps"), placed).at["apps"])
    }

    @Test
    fun aTabletKeepsOneArrangementUprightAndAnotherTurned() {
        // 800 × 1280 has 8 columns both ways: each way up keeps its own, so upright stays as today.
        val s = Home.migrate(emptyList())
        val side = Home.place(s, 0, desk(1280f, 800f), wide = true, needs)
        val up = Home.place(side.state, 0, desk(800f, 1280f), wide = false, needs)
        assertEquals(Box(1, 0, 6, 232), up.layout.laid.getValue("clock").box)
        assertEquals(0, up.layout.laid.getValue("apps").box.x)
        assertEquals(setOf(8, 108), up.state.at.getValue("clock").keys)
    }

    @Test
    fun aTabletAsTodayToo() {
        val s = Home.migrate(emptyList())
        // 800 × 1280: 8 columns of 81; the card in 6 of them, in the middle, as 520 dp centred is today.
        val p = Home.place(s, 0, desk(800f, 1280f), wide = false, needs)
        assertEquals(Box(1, 0, 6, 232), p.layout.laid.getValue("clock").box)
        // 1280 × 800: 8 of 141; the card in 3 (439 dp) at the left and the favourites in 3 at the right, as the 440 dp panes are today.
        val q = Home.place(s, 0, desk(1280f, 800f), wide = true, needs)
        assertEquals(Box(0, 0, 3, 232), q.layout.laid.getValue("clock").box)
        assertEquals(5, q.layout.laid.getValue("apps").box.x)
    }

    @Test
    fun placesTakenAreKeptAndShowTheSameNextTime() {
        val s = Home.migrate(emptyList())
        val d = desk(412f, 915f)
        val first = Home.place(s, 0, d, wide = false, needs)
        assertEquals(Place(0, 0, Edge.TOP), first.state.at.getValue("clock").getValue(4))
        assertEquals(Place(0, 0, Edge.BOTTOM), first.state.at.getValue("apps").getValue(4))
        assertEquals(Size(4, 0), first.state.size.getValue("apps").getValue(4))
        val again = Home.place(first.state, 0, d, wide = false, needs)
        assertEquals(first.layout.laid, again.layout.laid)
        assertEquals(first.state, again.state)
        // With a taller status bar the favourites give up its height; the card stays.
        val shorter = d.copy(height = d.height - 24)
        val third = Home.place(first.state, 0, shorter, wide = false, needs)
        assertEquals(first.layout.laid.getValue("clock"), third.layout.laid.getValue("clock"))
        assertEquals(first.layout.laid.getValue("apps").box.h - 24, third.layout.laid.getValue("apps").box.h)
    }

    @Test
    fun turningLosesNothingAndComesBackAsItWas() {
        var s = Home.migrate(emptyList())
        val up = desk(412f, 915f)
        val side = desk(915f, 412f)
        // A weather under the card, upright.
        val a = Home.Arranging(Home.place(s, 0, up, false, needs).state)
        a.add("weather", 0, 4, Box(0, 248, 4, 216), up.height, Size(4, 0))
        s = a.keep().state
        val there = Home.place(s, 0, up, false, needs)
        assertEquals(Box(0, 248, 4, 216), there.layout.laid.getValue("weather").box)
        assertEquals(Box(0, 480, 4, up.height - 480), there.layout.laid.getValue("apps").box)
        // Landscape, never seen: card left, favourites right, and the weather where the columns have room.
        val turned = Home.place(there.state, 0, side, true, needs)
        val boxes = turned.layout.laid.values.map { it.box }
        boxes.forEachIndexed { i, b -> assertTrue(HomeGrid.clear(b, boxes.filterIndexed { j, _ -> j != i })) }
        assertNotNull(turned.layout.laid["weather"])
        // Back upright: as it was.
        val back = Home.place(turned.state, 0, up, false, needs)
        assertEquals(there.layout.laid, back.layout.laid)
    }

    @Test
    fun aPageOfWidgetsTurnedLandscapeFitsWithoutScrolling() {
        // Upright, one under the other; on a phone turned, 336 dp tall: none goes under everything.
        val up = desk(412f, 915f)
        val side = desk(915f, 412f)
        val a = Home.Arranging(Home.place(Home.migrate(emptyList()), 0, up, false, needs).state)
        a.add("weather", 1, 4, Box(0, 0, 4, 216), up.height, Size(4, 0))
        a.add("calendar", 1, 4, Box(0, 232, 4, 376), up.height, Size(4, 376))
        a.add("media", 1, 4, Box(0, 624, 4, 160), up.height, Size(4, 0))
        val s = a.keep().state
        val turned = Home.place(s, 1, side, true, needs)
        assertFalse(turned.layout.laid.toString(), turned.layout.laid.values.any { it.below })
        assertEquals(side.height, turned.layout.height)
        // The calendar gave up height to fit; the music went narrower beside it.
        assertEquals(side.height, turned.layout.laid.getValue("calendar").box.h)
        assertEquals(2, turned.layout.laid.getValue("media").box.w)
    }

    @Test
    fun aSecondPageComesAndGoes() {
        val d = desk(412f, 915f)
        val s = Home.place(Home.migrate(emptyList()), 0, d, false, needs).state
        val a = Home.Arranging(s)
        a.add("note", 1, 4, Box(0, 0, 2, 176), d.height, Size(2, 176), mapOf("text" to "milk"))
        assertEquals(2, Home.pages(a.now))
        // Back to the first page: the second is left empty, and goes once it's kept.
        a.move("note", 0, 4, Box(0, 248, 2, 176), d.height)
        val kept = a.keep()
        assertEquals(1, Home.pages(kept.state))
        assertEquals(0, kept.state.page["note"])
        // Moved to another page, it keeps no place in the other classes.
        val b = Home.Arranging(kept.state.copy(at = kept.state.at + ("note" to mapOf(4 to Place(0, 248, Edge.TOP), 8 to Place(4, 0, Edge.TOP)))))
        b.move("note", 1, 4, Box(0, 0, 2, 176), d.height)
        assertEquals(mapOf(4 to Place(0, 0, Edge.TOP)), b.now.at["note"])
    }

    @Test
    fun emptyPagesCloseUp() {
        val s = Home.State(on = listOf("clock", "note", "photo"), page = mapOf("clock" to 0, "note" to 2, "photo" to 4))
        assertEquals(mapOf("clock" to 0, "note" to 1, "photo" to 2), Home.compact(s).page)
        assertEquals(5, Home.pages(s))
        assertEquals(3, Home.pages(Home.compact(s)))
    }

    @Test
    fun theCrossTurnsOffOrTakesAway() {
        val s = Home.State(
            on = listOf("clock", "apps", "weather", "note", "note-2", "photo", "android"),
            page = mapOf("clock" to 0, "apps" to 0, "weather" to 1, "note" to 1, "note-2" to 1, "photo" to 1, "android" to 1),
            at = mapOf("weather" to mapOf(4 to Place(0, 0, Edge.TOP))),
            opts = mapOf(
                "weather" to mapOf("place" to "Lugo"), "note" to mapOf("text" to "milk"), "note-2" to mapOf("text" to "  "),
                "photo" to mapOf("v" to 2L), "android" to mapOf("id" to 37L), "apps" to mapOf("keys" to listOf("a")),
            ),
        )
        val a = Home.Arranging(s)
        // Turned off: its place and its settings stay for when it's back.
        assertFalse(a.remove("weather"))
        assertFalse("weather" in a.now.on)
        assertEquals(mapOf("place" to "Lugo"), a.now.opts["weather"])
        assertEquals(Place(0, 0, Edge.TOP), a.now.at.getValue("weather").getValue(4))
        // Gone for good: notes, photos, Android's widgets.
        assertTrue(a.remove("note"))
        assertTrue(a.remove("note-2"))
        assertTrue(a.remove("photo"))
        assertTrue(a.remove("android"))
        assertNull(a.now.opts["note"])
        // What asks for a second tap: those with something in them, not the empty note.
        assertEquals(listOf("note", "photo", "android"), a.lost())
        val kept = a.keep()
        assertEquals(listOf("photo", "photo.staged"), kept.remove)
        assertEquals(listOf(37), kept.release)
        assertEquals(1, Home.pages(kept.state))
        // Undone: all as it was, nothing taken away.
        val undone = a.undo()
        assertEquals(s, undone.state)
        assertTrue(undone.remove.isEmpty() && undone.release.isEmpty())
    }

    @Test
    fun stoppedWhileArrangingKeepsAllButWhatAskedForASecondTap() {
        val s = Home.State(
            on = listOf("clock", "apps", "note", "note-2", "photo"),
            page = mapOf("clock" to 0, "apps" to 0, "note" to 1, "note-2" to 1, "photo" to 1),
            at = mapOf("note" to mapOf(4 to Place(0, 0, Edge.TOP))),
            size = mapOf("note" to mapOf(4 to Size(2, 176))),
            opts = mapOf("note" to mapOf("text" to "milk"), "note-2" to mapOf("text" to ""), "photo" to mapOf("v" to 1L), "apps" to mapOf("keys" to listOf("a"))),
        )
        val a = Home.Arranging(s)
        assertTrue(a.loses("note") && a.loses("photo") && a.loses("apps"))
        assertFalse(a.loses("note-2") || a.loses("clock"))
        a.move("clock", 1, 4, Box(2, 200, 2, 232), 819)
        a.remove("note")
        a.remove("note-2")
        a.remove("photo")
        a.spare()
        assertTrue(a.lost().isEmpty())
        val kept = a.keep()
        // What was moved stays moved; the note and the photo come back as they were; the empty note goes.
        assertEquals(1, kept.state.page["clock"])
        assertEquals(listOf("clock", "apps", "note", "photo"), kept.state.on)
        assertEquals(mapOf("text" to "milk"), kept.state.opts["note"])
        assertEquals(Place(0, 0, Edge.TOP), kept.state.at.getValue("note").getValue(4))
        assertEquals(Size(2, 176), kept.state.size.getValue("note").getValue(4))
        assertTrue(kept.remove.isEmpty())
        assertNull(kept.state.opts["note-2"])
    }

    @Test
    fun aPageSettledWhileArrangingIsKeptWithIt() {
        val d = desk(412f, 915f)
        val s = Home.migrate(emptyList())
        val a = Home.Arranging(s)
        val placed = Home.place(a.now, 0, d, wide = false, needs)
        a.settle(listOf("clock", "apps"), placed.state)
        assertEquals(placed.state.at, a.keep().state.at)
        // Undone, as it was: the places are found again next time.
        assertEquals(s, a.undo().state)
    }

    @Test
    fun whatWasPutInWhileArrangingGoesIfUndone() {
        val d = desk(412f, 915f)
        val s = Home.place(Home.migrate(emptyList()), 0, d, false, needs).state
        val a = Home.Arranging(s)
        val photo = a.add("photo", 1, 4, Box(0, 0, 4, 248), d.height, Size(4, 248))
        a.picture(photo)
        a.bind(41)
        val android = a.add("android", 1, 4, Box(0, 264, 4, 160), d.height, Size(4, 160), mapOf("id" to 41L))
        assertEquals("photo", photo)
        assertEquals("android", android)
        assertTrue(a.lost().isEmpty())
        val undone = a.undo()
        assertEquals(listOf("photo.staged"), undone.remove)
        assertEquals(listOf(41), undone.release)
        val kept = a.keep()
        assertEquals(listOf("photo"), kept.move)
        assertTrue(kept.release.isEmpty())
        // Put in and thrown away before it's kept: both files go, and its id.
        a.remove(photo)
        a.remove(android)
        val gone = a.keep()
        assertEquals(listOf("photo", "photo.staged"), gone.remove)
        assertEquals(listOf(41), gone.release)
    }

    @Test
    fun appsFromListToListAndToANewOne() {
        val d = desk(412f, 915f)
        var s = Home.place(Home.migrate(listOf("a", "b", "c")), 0, d, false, needs).state
        val a = Home.Arranging(s)
        val list = a.dropApp("b", "apps", 1, 4, Box(0, 0, 2, 120), d.height)
        assertEquals("apps-2", list)
        assertEquals(listOf("a", "c"), Home.keys(a.now, "apps"))
        assertEquals(listOf("b"), Home.keys(a.now, "apps-2"))
        a.moveApp("c", "apps", "apps-2", 0)
        assertEquals(listOf("c", "b"), Home.keys(a.now, "apps-2"))
        a.moveApp("b", "apps-2", "apps-2", 0)
        assertEquals(listOf("b", "c"), Home.keys(a.now, "apps-2"))
        // A list emptied stays (its placeholder says so); removing it then loses nothing.
        a.moveApp("a", "apps", "apps-2", 9)
        assertTrue(Home.keys(a.now, "apps").isEmpty())
        assertTrue(a.remove("apps"))
        assertTrue(a.lost().isEmpty())
        s = a.keep().state
        // The drawer's Add to home: the current page's first list, else the first there is.
        assertEquals("apps-2", Home.listFor(s, 0))
        assertEquals(listOf("b", "c"), Home.keys(Home.forget(s, "a"), "apps-2"))
        assertEquals(listOf("b", "z", "a"), Home.keys(Home.rename(s, "c", "z"), "apps-2"))
        assertNull(Home.listFor(Home.State(on = listOf("clock")), 0))
    }

    @Test
    fun theMenusOfAnAppWriteToItsList() {
        var s = Home.migrate(null)
        assertFalse(Home.chosen(s, "apps"))
        s = Home.setKeys(s, "apps", listOf("a", "b", "c"))
        assertTrue(Home.chosen(s, "apps"))
        assertTrue(Home.chosen(Home.setKeys(s, "apps", emptyList()), "apps"))
        assertEquals(listOf("a", "b", "c", "d"), Home.keys(Home.addKey(Home.addKey(s, "apps", "d"), "apps", "d"), "apps"))
        assertEquals(listOf("b", "a", "c"), Home.keys(Home.moveKey(s, "apps", "a", 1), "apps"))
        assertEquals(listOf("a", "b", "c"), Home.keys(Home.moveKey(s, "apps", "a", -1), "apps"))
        assertEquals(listOf("a", "c", "b"), Home.keys(Home.moveKey(s, "apps", "b", 9), "apps"))
        assertEquals("apps", Home.listWith(s, "b", 3))
        assertNull(Home.listWith(s, "z", 0))
        // With no list anywhere, Add to home makes one on the page it's on.
        val (t, list) = Home.listOn(Home.State(on = listOf("clock"), page = mapOf("clock" to 0)), 1)
        assertEquals("apps", list)
        assertEquals(1, t.page["apps"])
        assertEquals(listOf("clock", "apps"), t.on)
        assertEquals(s to "apps", Home.listOn(s, 0))
    }

    @Test
    fun aPlaceKeptForTheOneThatReachesTheNextKeepsItsEdge() {
        val d = desk(412f, 915f)
        val a = Home.Arranging(Home.place(Home.migrate(emptyList()), 0, d, false, needs).state)
        a.move("apps", 0, 4, Box(0, 248, 4, d.height - 248), d.height, fill = true, edge = Edge.BOTTOM)
        assertEquals(Place(0, 0, Edge.BOTTOM), a.now.at.getValue("apps").getValue(4))
    }

    @Test
    fun anotherNoteBesideTheFirstAsBigUnderTheNextName() {
        val d = desk(412f, 915f)
        var s = Home.State(on = listOf("clock", "note"), page = mapOf("clock" to 0, "note" to 1))
        val (t, name) = Home.added(s, "note", 1, 4, Box(2, 0, 2, 176), d.height, Size(2, 176))
        assertEquals("note-2", name)
        assertEquals(listOf("clock", "note", "note-2"), t.on)
        assertEquals(1, t.page["note-2"])
        assertEquals(Place(2, 0, Edge.TOP), t.at.getValue("note-2").getValue(4))
        assertEquals(Size(2, 176), t.size.getValue("note-2").getValue(4))
        // Not a name taken while arranging, nor the second time.
        assertEquals("note-3", Home.added(s, "note", 1, 4, Box(0, 0, 2, 176), d.height, Size(2, 176), taken = listOf("note-2")).second)
        assertEquals("note-3", Home.added(t, "note", 1, 4, Box(0, 200, 2, 176), d.height, Size(2, 176)).second)
        // One of a kind there is one of comes back as itself, its places elsewhere kept on the page it was on.
        s = s.copy(on = listOf("note"), page = mapOf("note" to 1), at = mapOf("clock" to mapOf(104 to Place(0, 0, Edge.TOP))))
        val (back, clock) = Home.added(s, "clock", 0, 4, Box(0, 0, 4, 232), d.height, Size(4, 0))
        assertEquals("clock", clock)
        assertEquals(setOf(4, 104), back.at.getValue("clock").keys)
        assertEquals(setOf(4), Home.added(s, "clock", 1, 4, Box(0, 0, 4, 232), d.height, Size(4, 0)).first.at.getValue("clock").keys)
    }

    @Test
    fun aWidgetsSettingsAreWhatTheFileKeeps() {
        val s = Home.State(on = listOf("note"), page = mapOf("note" to 0))
        val t = Home.option(s, "note", "text", "# Shopping\n- [ ] milk")
        assertEquals("# Shopping\n- [ ] milk", t.opts.getValue("note")["text"])
        assertEquals(t, Home.read(Home.write(t)))
        assertEquals(3L, Home.option(s, "note", "n", 3).opts.getValue("note")["n"])
        assertEquals(listOf("a"), Home.option(s, "note", "keys", listOf("a")).opts.getValue("note")["keys"])
        // What home.json wouldn't keep, or for what can't be on the home, changes nothing.
        assertEquals(s, Home.option(s, "note", "text", "x".repeat(Home.MAX_TEXT + 1)))
        assertEquals(s, Home.option(s, "note", "n", Double.NaN))
        assertEquals(s, Home.option(s, "note", "keys", listOf(1, 2)))
        assertEquals(s, Home.option(s, "note", "what", Any()))
        assertEquals(s, Home.option(s, "nothing", "text", "x"))
        assertFalse(Home.option(t, "note", "text", null).opts.getValue("note").containsKey("text"))
    }

    @Test
    fun aSettingChangedWhileArrangingGoesBackWithTheRest() {
        val s = Home.option(Home.State(on = listOf("note"), page = mapOf("note" to 0)), "note", "text", "a")
        val a = Home.Arranging(s)
        a.option("note", "text", "b")
        assertEquals("b", a.now.opts.getValue("note")["text"])
        assertEquals("a", a.undo().state.opts.getValue("note")["text"])
        assertEquals("b", a.keep().state.opts.getValue("note")["text"])
    }
}
