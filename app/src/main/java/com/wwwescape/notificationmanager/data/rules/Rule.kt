package com.wwwescape.notificationmanager.data.rules

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * A stretch of time on chosen days, in local wall-clock time: either every week on [days], or on
 * every date from [startDate] to [endDate] (inclusive; equal for a single day), when those are set.
 *
 * [startMinute] and [endMinute] are minutes since midnight (0–1439). When the end is at or
 * before the start, the window runs past midnight and belongs to the day it starts on: Friday
 * 18:00–09:00 runs from Friday evening to Saturday morning. Equal start and end means the whole
 * day. With a date range the times repeat on each date in it, so "24 Dec–2 Jan, all day" is one
 * continuous block.
 */
data class TimeWindow(
    val days: Set<DayOfWeek>,
    val startMinute: Int,
    val endMinute: Int,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
) {
    val crossesMidnight: Boolean get() = endMinute <= startMinute

    val isAllDay: Boolean get() = startMinute == endMinute

    /** True for a one-off date or date range rather than a weekly repeat. */
    val isDated: Boolean get() = startDate != null

    /** The last date of a dated window (its start, for a single day). */
    val lastDate: LocalDate? get() = endDate ?: startDate

    /** Whether an occurrence of this window starts on [date]. */
    fun startsOn(date: LocalDate): Boolean {
        val first = startDate ?: return date.dayOfWeek in days
        return !date.isBefore(first) && !date.isAfter(lastDate!!)
    }

    /** Length in minutes, 1–1440. */
    val lengthMinutes: Int
        get() = if (crossesMidnight) MINUTES_PER_DAY - startMinute + endMinute else endMinute - startMinute

    companion object {
        const val MINUTES_PER_DAY = 24 * 60
    }
}

/**
 * One set of apps to mute, and when.
 *
 * - [enabled] is the rule's own switch. It's what the home screen, the Quick Settings tile and the
 *   widget toggle.
 * - With no [windows] the rule is *on demand*: it mutes for as long as it's switched on.
 *   With windows it's *scheduled*: switched on, it mutes only inside them.
 * - [endsAt] (epoch millis), when set, switches the rule off by itself at that moment — "mute
 *   until I'm back from leave".
 */
data class Rule(
    val id: String,
    val name: String,
    val packages: Set<String>,
    val enabled: Boolean = false,
    val windows: List<TimeWindow> = emptyList(),
    val endsAt: Long? = null,
) {
    val isScheduled: Boolean get() = windows.isNotEmpty()
}

/** Well-known work apps, offered as a starting point. Only the ones installed are preselected. */
val SUGGESTED_WORK_PACKAGES = listOf(
    "com.microsoft.teams",
    "com.microsoft.office.outlook",
    "com.Slack",
    "com.google.android.apps.dynamite", // Google Chat
    "us.zoom.videomeetings",
    "com.cisco.webex.meetings",
    "com.microsoft.skydrive", // OneDrive
    "com.microsoft.sharepoint",
    "com.microsoft.todos",
    "com.microsoft.office.officehubrow", // Microsoft 365
    "com.atlassian.android.jira.core",
    "com.atlassian.confluence.server",
)
