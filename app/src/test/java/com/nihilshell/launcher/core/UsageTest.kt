package com.nihilshell.launcher.core

import com.nihilshell.launcher.core.Usage.Change
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class UsageTest {
    private val zone = ZoneId.of("Europe/Madrid")

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int = 0): Long =
        LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun minutesFallInTheirHours() {
        val now = at(2026, 12, 21, 23)
        val w = Usage.week(listOf(Change(at(2026, 12, 21, 9, 50), true), Change(at(2026, 12, 21, 10, 20), false)), now, zone)
        assertEquals(7, w.days.size)
        assertEquals(10, w.days[6][9])
        assertEquals(20, w.days[6][10])
        assertEquals(30, w.today)
        assertEquals(0, w.days[5].sum())
    }

    @Test
    fun onAtMidnightCountsInBothDays() {
        val now = at(2026, 12, 21, 12)
        val w = Usage.week(listOf(Change(at(2026, 12, 20, 23, 40), true), Change(at(2026, 12, 21, 0, 15), false)), now, zone)
        assertEquals(20, w.days[5][23])
        assertEquals(15, w.days[6][0])
    }

    @Test
    fun onWhenTheWeekBeganAndOnNow() {
        val now = at(2026, 12, 21, 12, 30)
        // The first change in the week turns it off: it was on from the week's start.
        val w = Usage.week(listOf(Change(at(2026, 12, 15, 0, 10), false), Change(at(2026, 12, 21, 12), true)), now, zone)
        assertEquals(10, w.days[0][0])
        assertEquals(30, w.days[6][12])
        assertEquals(30, w.today)
    }

    @Test
    fun beforeTheWeekAndAfterNowCountNothing() {
        val now = at(2026, 12, 21, 12)
        val w = Usage.week(listOf(Change(at(2026, 12, 1, 10), true), Change(at(2026, 12, 1, 11), false), Change(at(2026, 12, 22, 10), true)), now, zone)
        assertEquals(0, w.days.sumOf { it.sum() })
    }

    @Test
    fun aDayThatChangesTheTime() {
        // 25 October 2026: at 03:00 the clocks go back to 02:00, so its 2 o'clock hour comes twice.
        val now = at(2026, 10, 26, 12)
        val start = java.time.ZonedDateTime.of(2026, 10, 25, 1, 30, 0, 0, zone).toInstant().toEpochMilli()
        val end = start + 2 * 3600_000L
        val w = Usage.week(listOf(Change(start, true), Change(end, false)), now, zone)
        assertEquals(120, w.days[5].sum())
        assertEquals(30, w.days[5][1])
        assertEquals(90, w.days[5][2])
    }

    @Test
    fun saidInHoursAndMinutes() {
        val hm = { h: Int, m: Int -> "$h h $m min" }
        val m = { x: Int -> "$x min" }
        assertEquals("2 h 14 min", Usage.said(134, hm, m))
        assertEquals("45 min", Usage.said(45, hm, m))
        assertEquals("0 min", Usage.said(0, hm, m))
    }
}
