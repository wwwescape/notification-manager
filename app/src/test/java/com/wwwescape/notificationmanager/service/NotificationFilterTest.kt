package com.wwwescape.notificationmanager.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationFilterTest {

    private fun canHold(
        pkg: String = "com.microsoft.teams",
        ongoing: Boolean = false,
        foreground: Boolean = false,
        clearable: Boolean = true,
    ) = NotificationFilter.canHold(pkg, OWN, ongoing, foreground, clearable)

    @Test
    fun ordinaryNotificationCanBeHeld() = assertTrue(canHold())

    @Test
    fun neverHoldsOwnSummary() = assertFalse(canHold(pkg = OWN))

    @Test
    fun neverHoldsOngoingCallsOrMedia() = assertFalse(canHold(ongoing = true))

    @Test
    fun neverHoldsForegroundServices() = assertFalse(canHold(foreground = true))

    @Test
    fun neverHoldsWhatTheUserCantClear() = assertFalse(canHold(clearable = false))

    @Test
    fun groupSummariesAreHiddenButNotLogged() {
        assertFalse(NotificationFilter.shouldLog(isGroupSummary = true))
        assertTrue(NotificationFilter.shouldLog(isGroupSummary = false))
    }

    @Test
    fun clipTrimsAndCaps() {
        assertNull(NotificationFilter.clip(null))
        assertNull(NotificationFilter.clip("   "))
        assertEquals("Hi", NotificationFilter.clip("  Hi \n"))
        val clipped = NotificationFilter.clip("a".repeat(500), max = 10)!!
        assertEquals(10, clipped.length)
        assertTrue(clipped.endsWith("…"))
    }

    private companion object {
        const val OWN = "com.wwwescape.notificationmanager"
    }
}
