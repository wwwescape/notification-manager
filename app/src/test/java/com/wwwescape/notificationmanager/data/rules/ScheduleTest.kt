package com.wwwescape.notificationmanager.data.rules

import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val weekdays = (1..5).map { DayOfWeek.of(it) }.toSet()

    // 2026-12-07 is a Monday.
    private fun at(day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun rule(
        enabled: Boolean = true,
        windows: List<TimeWindow> = emptyList(),
        endsAt: Long? = null,
        packages: Set<String> = setOf("com.microsoft.teams"),
    ) = Rule(id = "r", name = "Work", packages = packages, enabled = enabled, windows = windows, endsAt = endsAt)

    @Test
    fun onDemandRuleMutesWhileSwitchedOn() {
        assertTrue(Schedule.isActive(rule(), at(7, 10), zone))
        assertFalse(Schedule.isActive(rule(enabled = false), at(7, 10), zone))
    }

    @Test
    fun ruleWithoutAppsNeverMutes() {
        assertFalse(Schedule.isActive(rule(packages = emptySet()), at(7, 10), zone))
    }

    @Test
    fun endTimeStopsMutingExactlyAtThatMoment() {
        val r = rule(endsAt = at(7, 12))
        assertTrue(Schedule.isActive(r, at(7, 11, 59), zone))
        assertFalse(Schedule.isActive(r, at(7, 12), zone))
        assertEquals(at(7, 12), Schedule.nextChange(r, at(7, 9), zone))
    }

    @Test
    fun openEndedRuleHasNoNextChange() {
        assertNull(Schedule.nextChange(rule(), at(7, 9), zone))
        assertNull(Schedule.nextChange(rule(enabled = false, windows = listOf(TimeWindow(weekdays, 540, 1080))), at(7, 9), zone))
    }

    @Test
    fun sameDayWindowCoversStartButNotEnd() {
        val r = rule(windows = listOf(TimeWindow(weekdays, 9 * 60, 17 * 60)))
        assertFalse(Schedule.isActive(r, at(7, 8, 59), zone))
        assertTrue(Schedule.isActive(r, at(7, 9), zone))
        assertTrue(Schedule.isActive(r, at(7, 16, 59), zone))
        assertFalse(Schedule.isActive(r, at(7, 17), zone))
        assertFalse("Saturday isn't a weekday", Schedule.isActive(r, at(12, 10), zone))
    }

    @Test
    fun overnightWindowBelongsToTheDayItStarts() {
        // Friday 18:00 → Saturday 09:00 is covered; Saturday 18:00 → Sunday isn't (no Saturday start).
        val r = rule(windows = listOf(TimeWindow(weekdays, 18 * 60, 9 * 60)))
        assertTrue(Schedule.isActive(r, at(11, 23), zone)) // Friday night
        assertTrue(Schedule.isActive(r, at(12, 8, 59), zone)) // Saturday morning, carried over
        assertFalse(Schedule.isActive(r, at(12, 9), zone))
        assertFalse(Schedule.isActive(r, at(12, 20), zone)) // Saturday night
        assertFalse(Schedule.isActive(r, at(7, 8), zone)) // Monday morning: Sunday has no window
        assertTrue(Schedule.isActive(r, at(8, 8), zone)) // Tuesday morning, from Monday night
    }

    @Test
    fun equalStartAndEndMeansWholeDay() {
        val r = rule(windows = listOf(TimeWindow(setOf(SATURDAY, SUNDAY), 0, 0)))
        assertTrue(Schedule.isActive(r, at(12, 0), zone))
        assertTrue(Schedule.isActive(r, at(13, 23, 59), zone))
        assertFalse(Schedule.isActive(r, at(14, 0), zone))
        assertEquals(at(14, 0), Schedule.nextChange(r, at(12, 10), zone))
    }

    @Test
    fun nextChangeFindsTheNextWindowStartAcrossTheWeekend() {
        val r = rule(windows = listOf(TimeWindow(setOf(MONDAY), 18 * 60, 20 * 60)))
        // Saturday → next Monday 18:00.
        assertEquals(at(14, 18), Schedule.nextChange(r, at(12, 10), zone))
        // Inside the window → its end.
        assertEquals(at(7, 20), Schedule.nextChange(r, at(7, 19), zone))
    }

    @Test
    fun backToBackWindowsDontCountAsAChange() {
        // Friday 18:00–00:00 then Saturday all day: one continuous block until Sunday 00:00.
        val r = rule(
            windows = listOf(
                TimeWindow(setOf(FRIDAY), 18 * 60, 0),
                TimeWindow(setOf(SATURDAY), 0, 0),
            ),
        )
        assertEquals(at(13, 0), Schedule.nextChange(r, at(11, 20), zone))
    }

    @Test
    fun endTimeCutsAScheduleShort() {
        val r = rule(windows = listOf(TimeWindow(weekdays, 18 * 60, 9 * 60)), endsAt = at(8, 22))
        assertTrue(Schedule.isActive(r, at(8, 21), zone))
        assertEquals(at(8, 22), Schedule.nextChange(r, at(8, 21), zone))
        assertFalse(Schedule.isActive(r, at(9, 20), zone))
        assertNull(Schedule.nextChange(r, at(8, 23), zone))
    }

    @Test
    fun soonestChangeAcrossRules() {
        val a = rule(endsAt = at(7, 15)).copy(id = "a")
        val b = rule(windows = listOf(TimeWindow(weekdays, 12 * 60, 13 * 60))).copy(id = "b")
        assertEquals(at(7, 12), Schedule.nextChange(listOf(a, b), at(7, 10), zone))
    }

    @Test
    fun rulesMutingMatchesOnlyActiveRulesForThatApp() {
        val teams = rule().copy(id = "a")
        val outlookOff = rule(enabled = false, packages = setOf("com.microsoft.office.outlook")).copy(id = "b")
        val rules = listOf(teams, outlookOff)
        assertEquals(listOf(teams), Schedule.rulesMuting("com.microsoft.teams", rules, at(7, 10), zone))
        assertTrue(Schedule.rulesMuting("com.microsoft.office.outlook", rules, at(7, 10), zone).isEmpty())
        assertTrue(Schedule.rulesMuting("com.whatsapp", rules, at(7, 10), zone).isEmpty())
    }

    private fun date(day: Int): LocalDate = LocalDate.of(2026, 12, day)

    @Test
    fun singleDateAllDayCoversJustThatDay() {
        val r = rule(windows = listOf(TimeWindow(emptySet(), 0, 0, date(9), date(9))))
        assertFalse(Schedule.isActive(r, at(8, 23, 59), zone))
        assertTrue(Schedule.isActive(r, at(9, 0), zone))
        assertTrue(Schedule.isActive(r, at(9, 23, 59), zone))
        assertFalse(Schedule.isActive(r, at(10, 0), zone))
        assertEquals(at(9, 0), Schedule.nextChange(r, at(7, 10), zone))
        assertEquals(at(10, 0), Schedule.nextChange(r, at(9, 10), zone))
    }

    @Test
    fun todayCanBeTheDate() {
        val r = rule(windows = listOf(TimeWindow(emptySet(), 0, 0, date(7), date(7))))
        assertTrue(Schedule.isActive(r, at(7, 15), zone))
    }

    @Test
    fun longAllDayRangeReportsItsRealEnd() {
        // 7 Dec – 2 Jan: far beyond the ten days listed ahead, still one block ending 3 Jan 00:00.
        val r = rule(windows = listOf(TimeWindow(emptySet(), 0, 0, date(7), LocalDate.of(2027, 1, 2))))
        val end = LocalDate.of(2027, 1, 3).atStartOfDay(zone).toInstant().toEpochMilli()
        assertTrue(Schedule.isActive(r, at(20, 12), zone))
        assertEquals(end, Schedule.nextChange(r, at(7, 10), zone))
    }

    @Test
    fun dateRangeWithHoursRepeatsEachDay() {
        val r = rule(windows = listOf(TimeWindow(emptySet(), 9 * 60, 17 * 60, date(8), date(10))))
        assertFalse(Schedule.isActive(r, at(7, 10), zone))
        assertTrue(Schedule.isActive(r, at(9, 10), zone))
        assertFalse(Schedule.isActive(r, at(9, 18), zone))
        assertFalse(Schedule.isActive(r, at(11, 10), zone))
        assertEquals(at(9, 17), Schedule.nextChange(r, at(9, 10), zone))
    }

    @Test
    fun overnightHoursOnTheLastDateCarryIntoTheNextMorning() {
        val r = rule(windows = listOf(TimeWindow(emptySet(), 18 * 60, 9 * 60, date(10), date(10))))
        assertTrue(Schedule.isActive(r, at(11, 8), zone))
        assertFalse(Schedule.isActive(r, at(11, 18), zone))
    }

    @Test
    fun futureRangeFarAheadStillHasANextChange() {
        val r = rule(windows = listOf(TimeWindow(emptySet(), 0, 0, LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 5))))
        val start = LocalDate.of(2027, 3, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(start, Schedule.nextChange(r, at(7, 10), zone))
    }

    @Test
    fun pastDatesMeanTheRuleIsFinished() {
        val r = rule(windows = listOf(TimeWindow(emptySet(), 0, 0, date(1), date(3))))
        assertFalse(Schedule.isActive(r, at(7, 10), zone))
        assertNull(Schedule.nextChange(r, at(7, 10), zone))
        assertTrue(Schedule.isFinished(r, at(7, 10), zone))
        val weeklyToo = r.copy(windows = r.windows + TimeWindow(weekdays, 0, 0))
        assertFalse(Schedule.isFinished(weeklyToo, at(7, 10), zone))
    }

    @Test
    fun aDateEndsWhenItsLastHoursEndNotAtMidnight() {
        val day = TimeWindow(emptySet(), 9 * 60, 17 * 60, date(9), date(9))
        assertFalse(Schedule.hasEnded(day, at(9, 16, 59), zone))
        assertTrue(Schedule.hasEnded(day, at(9, 17), zone))
        val overnight = TimeWindow(emptySet(), 18 * 60, 9 * 60, date(9), date(9))
        assertFalse(Schedule.hasEnded(overnight, at(10, 8, 59), zone))
        assertTrue(Schedule.hasEnded(overnight, at(10, 9), zone))
        assertFalse("Weekly windows never end", Schedule.hasEnded(TimeWindow(weekdays, 0, 0), at(30, 0), zone))
    }

    @Test
    fun ruleIsFinishedTheMomentItsLastDateEnds() {
        val r = rule(windows = listOf(TimeWindow(emptySet(), 9 * 60, 17 * 60, date(9), date(9))))
        // The alarm for that moment is what lets the engine switch the rule off on time.
        assertEquals(at(9, 17), Schedule.nextChange(r, at(9, 10), zone))
        assertFalse(Schedule.isFinished(r, at(9, 16, 59), zone))
        assertTrue(Schedule.isFinished(r, at(9, 17), zone))
    }

    @Test
    fun endedDatesSortLastKeepingOrder() {
        val past = TimeWindow(emptySet(), 0, 0, date(1), date(2))
        val weekly = TimeWindow(weekdays, 18 * 60, 9 * 60)
        val upcoming = TimeWindow(emptySet(), 0, 0, date(20), date(21))
        val sorted = Schedule.pastLast(listOf(past, weekly, upcoming), at(7, 10), zone)
        assertEquals(listOf(1, 2, 0), sorted.map { it.index })
    }

    @Test
    fun windowLength() {
        assertEquals(15 * 60, TimeWindow(weekdays, 18 * 60, 9 * 60).lengthMinutes)
        assertEquals(24 * 60, TimeWindow(weekdays, 0, 0).lengthMinutes)
        assertEquals(60, TimeWindow(weekdays, 600, 660).lengthMinutes)
    }
}
