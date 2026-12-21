package com.nihilshell.launcher.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Days and events as the calendar widget shows them, on the phone's clock, as the desktop's Agenda.js:
 * events from the soonest, start and end in seconds; one without length ends as it starts.
 */
object Agenda {
    data class Event(val title: String, val allDay: Boolean, val start: Long, val end: Long)

    data class Day(val y: Int, val m: Int, val d: Int, val inMonth: Boolean)

    /** Seconds at the midnight a day begins, [m] from 1; a day past the month's end is the next month's. */
    fun midnight(y: Int, m: Int, d: Int, zone: ZoneId): Long =
        LocalDate.of(y, m, 1).plusDays((d - 1).toLong()).atStartOfDay(zone).toEpochSecond()

    fun touches(event: Event, from: Long, to: Long): Boolean =
        event.start < to && (event.end > from || (event.end == event.start && event.start >= from))

    /** The days of a month ([m] from 1) that have something: one lasting several marks each of them. */
    fun busy(events: List<Event>, y: Int, m: Int, zone: ZoneId): Set<Int> {
        val marked = HashSet<Int>()
        val first = midnight(y, m, 1, zone)
        val last = LocalDate.of(y, m, 1).plusMonths(1).atStartOfDay(zone).toEpochSecond()
        for (event in events) {
            if (!touches(event, first, last)) continue
            val end = minOf(maxOf(event.end, event.start + 1), last)
            var day = Instant.ofEpochSecond(maxOf(event.start, first)).atZone(zone).toLocalDate()
            while (day.atStartOfDay(zone).toEpochSecond() < end) {
                if (day.year == y && day.monthValue == m) marked += day.dayOfMonth
                day = day.plusDays(1)
            }
        }
        return marked
    }

    /** A month ([m] from 1) as six weeks from the week's [first] day (1 Monday … 7 Sunday): 42 days. */
    fun month(y: Int, m: Int, first: Int): List<Day> {
        val start = LocalDate.of(y, m, 1)
        val lead = (start.dayOfWeek.value - first + 7) % 7
        return (0 until 42).map { i ->
            val day = start.plusDays((i - lead).toLong())
            Day(day.year, day.monthValue, day.dayOfMonth, day.monthValue == m && day.year == y)
        }
    }

    /** The next [count] not over at [now] (seconds), those under way first, as they come. */
    fun upcoming(events: List<Event>, now: Long, count: Int): List<Event> =
        events.filter { it.end > now || (it.end == it.start && it.start >= now) }.take(count.coerceAtLeast(0))

    /** How many days from [now]'s to the one [seconds] falls on: 0 today, 1 tomorrow, -1 yesterday. */
    fun daysAway(seconds: Long, now: Long, zone: ZoneId): Long =
        ChronoUnit.DAYS.between(Instant.ofEpochSecond(now).atZone(zone).toLocalDate(), Instant.ofEpochSecond(seconds).atZone(zone).toLocalDate())

    /** What the desktop says for when: [words] give Now, Today, Today at, Tomorrow, Tomorrow at, and a day's name. */
    fun whenSaid(event: Event, now: Long, zone: ZoneId, words: Words): String {
        if (!event.allDay && event.start <= now && now < event.end) return words.now
        val start = Instant.ofEpochSecond(event.start).atZone(zone)
        val time = "%02d:%02d".format(start.hour, start.minute)
        val away = daysAway(event.start, now, zone)
        return when {
            away <= 0 -> if (event.allDay) words.today else words.todayAt(time)
            away == 1L -> if (event.allDay) words.tomorrow else words.tomorrowAt(time)
            else -> words.day(start.toLocalDate()).let { if (event.allDay) it else "$it, $time" }
        }
    }

    interface Words {
        val now: String
        val today: String
        val tomorrow: String
        fun todayAt(time: String): String
        fun tomorrowAt(time: String): String
        fun day(date: LocalDate): String
    }

    /**
     * Android keeps an all-day event from midnight to midnight in UTC: the same days, from the local midnights.
     * Others are as they are, in seconds.
     */
    fun fromAndroid(title: String, allDay: Boolean, beginMs: Long, endMs: Long, zone: ZoneId): Event {
        if (!allDay) return Event(title, false, beginMs / 1000, maxOf(endMs, beginMs) / 1000)
        val utc = ZoneId.of("UTC")
        val first = Instant.ofEpochMilli(beginMs).atZone(utc).toLocalDate()
        val after = Instant.ofEpochMilli(maxOf(endMs, beginMs)).atZone(utc).toLocalDate().let { if (it.isAfter(first)) it else first.plusDays(1) }
        return Event(title, true, first.atStartOfDay(zone).toEpochSecond(), after.atStartOfDay(zone).toEpochSecond())
    }
}
