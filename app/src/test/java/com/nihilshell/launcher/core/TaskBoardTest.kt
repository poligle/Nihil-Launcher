package com.nihilshell.launcher.core

import com.nihilshell.launcher.core.TaskBoard.Board
import com.nihilshell.launcher.core.TaskBoard.Card
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskBoardTest {
    private val now = 1_800_000_000_000L
    private fun card(id: String, text: String, column: Int, t: Long, p: Long = t) = Card(id, text, column, now + t, now + p)

    @Test
    fun shiftMovesOnePlaceInItsOwnColumn() {
        val board = Board(TaskBoard.ordered(listOf(card("a", "One", 0, 1), card("b", "Two", 0, 2), card("c", "Three", 0, 3), card("d", "Done", 2, 4))))
        val up = TaskBoard.shift(board, "b", -1, now + 10)
        assertEquals(listOf("b", "a", "c"), up.cards.filter { it.column == 0 }.map { it.id })
        val down = TaskBoard.shift(board, "b", 1, now + 10)
        assertEquals(listOf("a", "c", "b"), down.cards.filter { it.column == 0 }.map { it.id })
        assertEquals(0, down.cards.first { it.id == "b" }.column)
        assertEquals(listOf("d"), down.cards.filter { it.column == 2 }.map { it.id })
    }

    @Test
    fun shiftAtEitherEndChangesNothing() {
        val board = Board(TaskBoard.ordered(listOf(card("a", "One", 0, 1), card("b", "Two", 0, 2))))
        assertSame(board, TaskBoard.shift(board, "a", -1, now + 10))
        assertSame(board, TaskBoard.shift(board, "b", 1, now + 10))
        assertSame(board, TaskBoard.shift(board, "x", 1, now + 10))
    }

    @Test
    fun bothSidesChangedWhileApart() {
        val before = Board(listOf(card("a", "Entregar la práctica", 0, 1), card("b", "Keycaps", 0, 2)))
        val phone = Board(listOf(card("a", "Entregar la práctica", 1, 1, 10), card("b", "Keycaps", 0, 2), card("c", "Nilo v3", 0, 11)))
        val desktop = Board(listOf(card("a", "Entregar la práctica 2", 0, 12, 1)), mapOf("b" to now + 13))
        val merged = TaskBoard.merge(phone, desktop, now + 20)
        val a = merged.cards.first { it.id == "a" }
        assertEquals("Entregar la práctica 2", a.text)
        assertEquals(1, a.column)
        assertTrue(merged.cards.none { it.id == "b" })
        assertTrue(merged.cards.any { it.id == "c" })
        assertEquals(now + 13, merged.removed["b"])
        assertEquals(TaskBoard.merge(before, merged, now + 20), TaskBoard.merge(merged, before, now + 20))
    }

    @Test
    fun theSameWhicheverWayRoundAndHoweverOften() {
        val x = Board(listOf(card("a", "One", 0, 5), card("b", "Two", 2, 3)), mapOf("z" to now + 1))
        val y = Board(listOf(card("a", "Uno", 1, 4, 6), card("c", "Three", 0, 7)), mapOf("b" to now + 9))
        val xy = TaskBoard.merge(x, y, now + 10)
        assertEquals(xy, TaskBoard.merge(y, x, now + 10))
        assertEquals(xy, TaskBoard.merge(xy, x, now + 10))
        assertEquals(xy, TaskBoard.merge(TaskBoard.merge(xy, y, now + 10), x, now + 10))
    }

    @Test
    fun aLaterEditBringsBackARemovedCard() {
        val removed = Board(emptyList(), mapOf("a" to now + 5))
        val edited = Board(listOf(card("a", "Still to do", 0, 8, 1)))
        assertEquals(listOf("a"), TaskBoard.merge(removed, edited, now + 10).cards.map { it.id })
        val older = Board(listOf(card("a", "Old", 0, 3)))
        assertTrue(TaskBoard.merge(removed, older, now + 10).cards.isEmpty())
    }

    @Test
    fun removalsAreForgottenAfterSixtyDays() {
        val removed = Board(emptyList(), mapOf("a" to now))
        assertEquals(mapOf("a" to now), TaskBoard.merge(removed, Board(), now + 1000).removed)
        assertTrue(TaskBoard.merge(removed, Board(), now + TaskBoard.KEEP_REMOVED + 1).removed.isEmpty())
    }

    @Test
    fun putWhereItIsDroppedInItsColumnOrAnother() {
        var board = Board(listOf(card("a", "A", 0, 1), card("b", "B", 0, 2), card("c", "C", 0, 3), card("d", "D", 1, 4)))
        board = TaskBoard.place(board, "c", 0, 0, now + 10)
        assertEquals(listOf("c", "a", "b", "d"), board.cards.map { it.id })
        board = TaskBoard.place(board, "a", 0, 2, now + 11)
        assertEquals(listOf("c", "b", "a", "d"), board.cards.map { it.id })
        board = TaskBoard.place(board, "d", 0, 1, now + 12)
        assertEquals(listOf("c", "d", "b", "a"), board.cards.map { it.id })
        assertSame(board, TaskBoard.place(board, "d", 0, 1, now + 13))
        assertEquals(now + 12, board.cards.first { it.id == "d" }.placeStamp)
    }

    @Test
    fun anOrderKeptByTheOtherSideAndByOneFromBeforeRanks() {
        val desktop = TaskBoard.place(Board(listOf(card("a", "A", 0, 1), card("b", "B", 0, 2))), "b", 0, 0, now + 5)
        val older = Board(desktop.cards.map { it.copy(rank = null) })
        assertEquals(listOf("b", "a"), TaskBoard.merge(desktop, older, now + 9).cards.map { it.id })
        assertEquals(TaskBoard.merge(desktop, older, now + 9), TaskBoard.merge(older, desktop, now + 9))
        val moved = Board(listOf(card("a", "A", 1, 1, 7), card("b", "B", 0, 2, 5)))
        assertEquals(listOf("b" to 0, "a" to 1), TaskBoard.merge(desktop, moved, now + 9).cards.map { it.id to it.column })
    }

    @Test
    fun noRoomBetweenTwoRanksTheColumnAgain() {
        val tight = Board(listOf(card("a", "A", 0, 1).copy(rank = 1.0), card("b", "B", 0, 2).copy(rank = 1.0 + Math.ulp(1.0)), card("c", "C", 0, 3)))
        val placed = TaskBoard.place(tight, "c", 0, 1, now + 10)
        assertEquals(listOf("a", "c", "b"), placed.cards.map { it.id })
        assertEquals(listOf(now + 10.0, now + 11.0, now + 12.0), placed.cards.map { it.rank })
        assertTrue(placed.cards.all { it.placeStamp == now + 10 })
        assertEquals((now + 3).toDouble(), TaskBoard.rankAt(emptyList(), 0, now + 3))
    }

    @Test
    fun inTheOrderTheDesktopShows() {
        val board = Board(listOf(card("x", "Later", 0, 9), card("y", "Done", 2, 1), card("z", "Sooner", 0, 2)))
        assertEquals(listOf("z", "x", "y"), TaskBoard.merge(board, Board(), now + 10).cards.map { it.id })
        assertEquals(now + 9, TaskBoard.latest(board))
    }

    @Test
    fun onlyTheNewestRemovalsTheComputerTakes() {
        // 9,999 recent, two tied after them (the lower id stays, as on the desktop), and an oldest.
        val removed = HashMap<String, Long>()
        for (i in 0 until TaskBoard.REMOVED_MAX - 1) removed["n$i"] = now - i
        removed["t2"] = now - 20_000
        removed["t1"] = now - 20_000
        removed["old"] = now - 30_000
        val merged = TaskBoard.merge(Board(removed = removed), Board(), now + 1)
        assertEquals(TaskBoard.REMOVED_MAX, merged.removed.size)
        assertTrue("t1" in merged.removed && "n9998" in merged.removed)
        assertTrue("t2" !in merged.removed && "old" !in merged.removed)
        val few = mapOf("a" to now, "b" to now - 1)
        assertSame(few, TaskBoard.newest(few))
    }
}
