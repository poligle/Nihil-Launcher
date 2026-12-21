package com.nihilshell.launcher.core

import com.nihilshell.launcher.core.Agenda.Event
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

// The cases of the desktop's agenda.test.js, on a clock with summer time: the days that change it are where days go wrong.
class AgendaTest {
    private val zone = ZoneId.of("Europe/Madrid")

    private fun at(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0): Long =
        LocalDateTime.of(y, m, d, h, min).atZone(zone).toEpochSecond()

    private fun ev(title: String, start: Long, end: Long, allDay: Boolean = false) = Event(title, allDay, start, end)

    private val events = listOf(
        ev("Trip", at(2026, 10, 24), at(2026, 10, 27), true),
        ev("Lab", at(2026, 11, 19, 10), at(2026, 11, 19, 12)),
        ev("Reminder", at(2026, 11, 19, 18), at(2026, 11, 19, 18)),
        ev("Late", at(2026, 11, 19, 23), at(2026, 11, 20, 1)),
        ev("Day off", at(2026, 11, 20), at(2026, 11, 21), true),
        ev("Exam", at(2026, 12, 1, 9), at(2026, 12, 1, 11)),
    )

    private val words = object : Agenda.Words {
        override val now = "Now"
        override val today = "Today"
        override val tomorrow = "Tomorrow"
        override fun todayAt(time: String) = "Today, $time"
        override fun tomorrowAt(time: String) = "Tomorrow, $time"
        override fun day(date: LocalDate) = "${date.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} ${date.dayOfMonth}"
    }

    @Test
    fun whatTouchesADayFromMidnightToMidnight() {
        fun day(y: Int, m: Int, d: Int) = events.filter { Agenda.touches(it, Agenda.midnight(y, m, d, zone), Agenda.midnight(y, m, d + 1, zone)) }.map { it.title }
        assertEquals(listOf("Lab", "Reminder", "Late"), day(2026, 11, 19))
        assertEquals(listOf("Late", "Day off"), day(2026, 11, 20))
        assertEquals(emptyList<String>(), day(2026, 11, 21))
        // An all-day one ends at the next midnight, which isn't its day.
        assertEquals(emptyList<String>(), day(2026, 10, 27))
        assertEquals(listOf("Trip"), day(2026, 10, 25))
    }

    @Test
    fun theBusyDaysOfAMonthOneLastingSeveralMarkingEach() {
        assertEquals(setOf(24, 25, 26), Agenda.busy(events, 2026, 10, zone))
        assertEquals(setOf(19, 20), Agenda.busy(events, 2026, 11, zone))
        assertEquals(setOf(1), Agenda.busy(events, 2026, 12, zone))
        assertEquals(emptySet<Int>(), Agenda.busy(emptyList(), 2026, 12, zone))
    }

    @Test
    fun oneRunningIntoTheNextMonthMarksOnlyThisMonthsDays() {
        val long = listOf(ev("Holidays", at(2026, 12, 30), at(2027, 1, 3), true))
        assertEquals(setOf(30, 31), Agenda.busy(long, 2026, 12, zone))
        assertEquals(setOf(1, 2), Agenda.busy(long, 2027, 1, zone))
    }

    @Test
    fun aMonthAsSixWeeksFromTheFirstDayOfTheWeek() {
        val monday = Agenda.month(2026, 11, 1)
        assertEquals(42, monday.size)
        // 1 November 2026 is a Sunday: Monday first, six days of October lead.
        assertEquals(Agenda.Day(2026, 10, 26, false), monday[0])
        assertEquals(Agenda.Day(2026, 11, 1, true), monday[6])
        assertEquals(Agenda.Day(2026, 12, 6, false), monday[41])
        val sunday = Agenda.month(2026, 11, 7)
        assertEquals(Agenda.Day(2026, 11, 1, true), sunday[0])
    }

    @Test
    fun theNextOnesThoseUnderWayFirst() {
        val now = at(2026, 11, 19, 11)
        assertEquals(listOf("Lab", "Reminder", "Late"), Agenda.upcoming(events, now, 3).map { it.title })
        assertEquals(listOf("Exam"), Agenda.upcoming(events, at(2026, 11, 21), 5).map { it.title })
        assertEquals(emptyList<String>(), Agenda.upcoming(events, at(2026, 12, 2), 5).map { it.title })
    }

    @Test
    fun daysAwayAcrossTheChangeOfTime() {
        assertEquals(0L, Agenda.daysAway(at(2026, 10, 25, 23), at(2026, 10, 25, 1), zone))
        assertEquals(1L, Agenda.daysAway(at(2026, 10, 26, 0, 30), at(2026, 10, 25, 23, 30), zone))
        assertEquals(-1L, Agenda.daysAway(at(2026, 10, 24, 12), at(2026, 10, 25, 12), zone))
    }

    @Test
    fun whenAsTheDesktopSaysIt() {
        val now = at(2026, 11, 19, 11)
        assertEquals("Now", Agenda.whenSaid(events[1], now, zone, words))
        assertEquals("Today, 18:00", Agenda.whenSaid(events[2], now, zone, words))
        assertEquals("Tomorrow", Agenda.whenSaid(events[4], now, zone, words))
        assertEquals("Tue 1, 09:00", Agenda.whenSaid(events[5], now, zone, words))
    }

    @Test
    fun anAllDayEventFromAndroidKeepsItsDays() {
        // Android: 20 November, all day, kept from 00:00 to 00:00 UTC.
        val utc = ZoneId.of("UTC")
        val begin = LocalDate.of(2026, 11, 20).atStartOfDay(utc).toInstant().toEpochMilli()
        val end = LocalDate.of(2026, 11, 21).atStartOfDay(utc).toInstant().toEpochMilli()
        val e = Agenda.fromAndroid("Day off", true, begin, end, zone)
        assertEquals(at(2026, 11, 20), e.start)
        assertEquals(at(2026, 11, 21), e.end)
        assertEquals(setOf(20), Agenda.busy(listOf(e), 2026, 11, zone))
        // And a timed one is as it is.
        val t = Agenda.fromAndroid("Lab", false, at(2026, 11, 19, 10) * 1000, at(2026, 11, 19, 12) * 1000, zone)
        assertEquals(Event("Lab", false, at(2026, 11, 19, 10), at(2026, 11, 19, 12)), t)
    }
}
