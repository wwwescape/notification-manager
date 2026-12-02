package com.wwwescape.notificationmanager.util

import android.content.Context
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.data.rules.Rule
import com.wwwescape.notificationmanager.data.rules.Schedule
import com.wwwescape.notificationmanager.data.rules.TimeWindow
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/** Human wording for rules, shared by the screens, the tile and the widget. */
object RuleText {

    /** One line on what the rule is doing now: "Muting until Fri 09:00", "Off", … */
    fun status(context: Context, rule: Rule, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
        if (!rule.enabled) return context.getString(R.string.status_off)
        if (rule.packages.isEmpty()) return context.getString(R.string.status_no_apps)
        val active = Schedule.isActive(rule, now, zone)
        val next = Schedule.nextChange(rule, now, zone)
        if (Schedule.isFinished(rule, now, zone)) return context.getString(R.string.status_finished)
        return when {
            active && next == null -> context.getString(R.string.status_muting_open)
            active -> context.getString(R.string.status_muting_until, moment(context, next!!, now, zone))
            next != null -> context.getString(R.string.status_scheduled_next, moment(context, next, now, zone))
            else -> context.getString(R.string.status_off)
        }
    }

    /** "18:00", "tomorrow 09:00", "Fri 09:00" or "5 Jan 2027, 09:00". */
    fun moment(context: Context, at: Long, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
        val locale = locale(context)
        val time = Instant.ofEpochMilli(at).atZone(zone)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val clock = time.toLocalTime().format(timeFormatter(context))
        val days = java.time.temporal.ChronoUnit.DAYS.between(today, time.toLocalDate())
        return when {
            days == 0L -> clock
            days == 1L -> context.getString(R.string.moment_tomorrow, clock)
            days in 2..6 -> "${time.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)} $clock"
            else -> "${time.toLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))}, $clock"
        }
    }

    fun clock(context: Context, minuteOfDay: Int): String =
        LocalTime.of(minuteOfDay / 60 % 24, minuteOfDay % 60).format(timeFormatter(context))

    /** "Mon–Fri · 18:00–09:00", "24 Dec – 2 Jan · All day". */
    fun window(context: Context, window: TimeWindow): String = "${occurs(context, window)} · ${times(context, window)}"

    /** Which days: "Weekdays" for a weekly window, "Wed, 24 Dec" or "24 Dec – 2 Jan" for dates. */
    fun occurs(context: Context, window: TimeWindow): String =
        if (window.isDated) dates(context, window.startDate!!, window.lastDate!!) else days(context, window.days)

    /** "All day", "09:00–17:00" or "18:00–09:00 next day". */
    fun times(context: Context, window: TimeWindow): String = when {
        window.isAllDay -> context.getString(R.string.window_all_day)
        window.crossesMidnight -> context.getString(
            R.string.window_times_overnight,
            clock(context, window.startMinute),
            clock(context, window.endMinute),
        )
        else -> "${clock(context, window.startMinute)}–${clock(context, window.endMinute)}"
    }

    /** "Wed, 24 Dec" for one day, "24 Dec – 2 Jan" for a range; the year only when it isn't this year. */
    fun dates(context: Context, first: LocalDate, last: LocalDate): String {
        val locale = locale(context)
        val thisYear = LocalDate.now().year
        val withYear = first.year != thisYear || last.year != thisYear
        val dayMonth = DateTimeFormatter.ofPattern(if (withYear) "d MMM yyyy" else "d MMM", locale)
        return if (first == last) {
            "${first.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)}, ${first.format(dayMonth)}"
        } else {
            "${first.format(dayMonth)} – ${last.format(dayMonth)}"
        }
    }

    /** "Every day", "Weekdays", "Weekends", "Mon–Thu", "Mon, Wed, Fri". */
    fun days(context: Context, days: Set<DayOfWeek>): String {
        val locale = locale(context)
        val weekdays = (1..5).map { DayOfWeek.of(it) }.toSet()
        val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        return when (days) {
            DayOfWeek.values().toSet() -> context.getString(R.string.days_every_day)
            weekdays -> context.getString(R.string.days_weekdays)
            weekend -> context.getString(R.string.days_weekends)
            emptySet<DayOfWeek>() -> context.getString(R.string.days_none)
            else -> {
                val sorted = days.sorted()
                val contiguous = sorted.zipWithNext().all { (a, b) -> b.value == a.value + 1 }
                val name = { d: DayOfWeek -> d.getDisplayName(TextStyle.SHORT, locale) }
                if (contiguous && sorted.size >= 3) "${name(sorted.first())}–${name(sorted.last())}"
                else sorted.joinToString(", ") { name(it) }
            }
        }
    }

    /** Follows the device's 12/24-hour setting rather than only the locale. */
    private fun timeFormatter(context: Context): DateTimeFormatter = DateTimeFormatter.ofPattern(
        if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a",
        locale(context),
    )

    private fun locale(context: Context): Locale = context.resources.configuration.locales[0]
}
