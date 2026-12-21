package com.nihilshell.launcher.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Screen time, hour by hour, from when Android says the screen went on and off: a week of days, each of 24
 * hours with the minutes the screen was on in it, and today's total.
 */
object Usage {
    /** The screen went on ([on] true) or off at [at], in milliseconds. */
    data class Change(val at: Long, val on: Boolean)

    /** [days] of 24 hours, the oldest first and today last, in minutes on; [today] in minutes. */
    class Week(val days: List<IntArray>, val first: LocalDate) {
        val today: Int get() = days.lastOrNull()?.sum() ?: 0
    }

    /**
     * The 7 days up to [now]'s, from [changes] in order. A screen already on when the week began counts from
     * there, as one that is on now counts up to [now].
     */
    fun week(changes: List<Change>, now: Long, zone: ZoneId, days: Int = 7): Week {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val first = today.minusDays((days - 1).toLong())
        val from = first.atStartOfDay(zone).toInstant().toEpochMilli()
        val seconds = List(days) { IntArray(24) }
        // On before the first change in the week, if that change turns it off.
        var onSince: Long? = if (changes.firstOrNull { it.at >= from }?.on == false) from else null
        for (c in changes) {
            if (c.at > now) break
            if (c.on) {
                if (onSince == null) onSince = maxOf(c.at, from)
            } else {
                onSince?.let { add(seconds, maxOf(it, from), c.at, first, zone) }
                onSince = null
            }
        }
        onSince?.let { add(seconds, maxOf(it, from), now, first, zone) }
        return Week(seconds.map { day -> IntArray(24) { (day[it] + 30) / 60 } }, first)
    }

    // The seconds from [start] to [end] into the hours they fall in, across hours, days and changes of time.
    private fun add(seconds: List<IntArray>, start: Long, end: Long, first: LocalDate, zone: ZoneId) {
        var at = start
        while (at < end) {
            val moment = Instant.ofEpochMilli(at).atZone(zone)
            val hourEnd = moment.withMinute(0).withSecond(0).withNano(0).plusHours(1).toInstant().toEpochMilli()
            val until = minOf(end, hourEnd)
            val day = java.time.temporal.ChronoUnit.DAYS.between(first, moment.toLocalDate()).toInt()
            // The hour the clocks go back in comes twice: up to two hours in it.
            if (day in seconds.indices) seconds[day][moment.hour] = (seconds[day][moment.hour] + ((until - at) / 1000).toInt()).coerceAtMost(7200)
            at = until
        }
    }

    /** "2 h 14 min", "45 min", "0 min": the words come from [hours] and [minutes]. */
    fun said(minutes: Int, hours: (Int, Int) -> String, onlyMinutes: (Int) -> String): String =
        if (minutes >= 60) hours(minutes / 60, minutes % 60) else onlyMinutes(minutes)
}
