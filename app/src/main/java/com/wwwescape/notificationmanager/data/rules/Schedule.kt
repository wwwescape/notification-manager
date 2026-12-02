package com.wwwescape.notificationmanager.data.rules

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Pure timing logic: whether a rule mutes at a given moment, and when that next changes.
 * No Android APIs, so it's covered by JVM unit tests (see ScheduleTest).
 */
object Schedule {

    /** Whether [window] covers [time]. */
    fun contains(window: TimeWindow, time: ZonedDateTime): Boolean {
        val minute = time.hour * 60 + time.minute
        val today = time.toLocalDate()
        val yesterday = today.minusDays(1)
        if (window.isAllDay) {
            // A full-day window: it covers the whole of each of its days.
            return window.startsOn(today)
        }
        return if (!window.crossesMidnight) {
            window.startsOn(today) && minute >= window.startMinute && minute < window.endMinute
        } else {
            (window.startsOn(today) && minute >= window.startMinute) ||
                (window.startsOn(yesterday) && minute < window.endMinute)
        }
    }

    /** Whether [rule] mutes its apps at [nowMillis]. */
    fun isActive(rule: Rule, nowMillis: Long, zone: ZoneId): Boolean {
        if (!rule.enabled || rule.packages.isEmpty()) return false
        val endsAt = rule.endsAt
        if (endsAt != null && nowMillis >= endsAt) return false
        if (rule.windows.isEmpty()) return true
        val time = Instant.ofEpochMilli(nowMillis).atZone(zone)
        return rule.windows.any { contains(it, time) }
    }

    /** The active rules (in list order) muting [packageName] at [nowMillis]. */
    fun rulesMuting(packageName: String, rules: List<Rule>, nowMillis: Long, zone: ZoneId): List<Rule> =
        rules.filter { packageName in it.packages && isActive(it, nowMillis, zone) }

    /**
     * Every moment at which [rule] could start or stop muting soon — window starts and ends, and
     * its end time. Weekly windows are listed for the next eight days, which covers every weekly
     * pattern; a date range is listed from where it starts (or from yesterday, if it already
     * has) for ten days, plus its last day, so a long all-day range still reports its end.
     */
    private fun boundaries(rule: Rule, nowMillis: Long, zone: ZoneId): Sequence<Long> = sequence {
        rule.endsAt?.let { yield(it) }
        if (rule.windows.isEmpty()) return@sequence
        val yesterday = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().minusDays(1)
        for (window in rule.windows) {
            val days: List<LocalDate> = if (!window.isDated) {
                (0L..8L).map { yesterday.plusDays(it) }
            } else {
                val last = window.lastDate!!
                if (last.isBefore(yesterday)) continue
                val from = maxOf(window.startDate!!, yesterday)
                val to = minOf(last, from.plusDays(9))
                generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList() + last
            }
            for (day in days) {
                if (!window.startsOn(day)) continue
                val start = day.atStartOfDay(zone).plusMinutes(window.startMinute.toLong())
                yield(start.toInstant().toEpochMilli())
                yield(start.plusMinutes(window.lengthMinutes.toLong()).toInstant().toEpochMilli())
            }
        }
    }

    /** When a dated window's last occurrence ends (the next morning, for overnight hours); null for weekly ones. */
    fun endOf(window: TimeWindow, zone: ZoneId): Long? {
        val last = window.lastDate ?: return null
        return last.atStartOfDay(zone)
            .plusMinutes(window.startMinute.toLong() + window.lengthMinutes)
            .toInstant().toEpochMilli()
    }

    /** Whether [window] is a date or date range whose last occurrence is over. Weekly windows never end. */
    fun hasEnded(window: TimeWindow, nowMillis: Long, zone: ZoneId): Boolean =
        endOf(window, zone)?.let { nowMillis >= it } ?: false

    /**
     * Whether [rule] has nothing left to do: scheduled, and every window is a date or range that
     * has ended. [BlockEngine] switches such rules off.
     */
    fun isFinished(rule: Rule, nowMillis: Long, zone: ZoneId): Boolean =
        rule.windows.isNotEmpty() && rule.windows.all { hasEnded(it, nowMillis, zone) }

    /** Ended dated windows last, otherwise keeping their order — how the editor lists them. */
    fun pastLast(windows: List<TimeWindow>, nowMillis: Long, zone: ZoneId): List<IndexedValue<TimeWindow>> =
        windows.withIndex().sortedBy { hasEnded(it.value, nowMillis, zone) }

    /**
     * The first moment after [nowMillis] at which [rule]'s state really changes, or null if it
     * never does (switched off, or on demand with no end). Candidate boundaries where the state
     * stays the same — two back-to-back windows — are skipped.
     */
    fun nextChange(rule: Rule, nowMillis: Long, zone: ZoneId): Long? {
        if (!rule.enabled) return null
        val current = isActive(rule, nowMillis, zone)
        return boundaries(rule, nowMillis, zone)
            .filter { it > nowMillis }
            .sorted()
            .firstOrNull { isActive(rule, it, zone) != current }
    }

    /** The soonest [nextChange] across [rules], used to arm the next alarm. */
    fun nextChange(rules: List<Rule>, nowMillis: Long, zone: ZoneId): Long? =
        rules.mapNotNull { nextChange(it, nowMillis, zone) }.minOrNull()
}
