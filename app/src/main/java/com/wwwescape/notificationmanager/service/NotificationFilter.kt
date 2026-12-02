package com.wwwescape.notificationmanager.service

/**
 * Which notifications may be held at all, whatever the rules say. Pure, so it's unit tested.
 *
 * - Never this app's own (the end-of-block summary).
 * - Never ongoing or foreground-service notifications: a call in progress, navigation, music,
 *   a running upload. Android won't let a listener remove them anyway, and hiding the
 *   notification of something that's running would only hide that it's running.
 * - Never ones the user can't clear.
 */
object NotificationFilter {

    fun canHold(
        packageName: String,
        ownPackage: String,
        isOngoing: Boolean,
        isForegroundService: Boolean,
        isClearable: Boolean,
    ): Boolean = packageName != ownPackage && !isOngoing && !isForegroundService && isClearable

    /** Group summaries ("3 new messages") are hidden with their group but not logged twice. */
    fun shouldLog(isGroupSummary: Boolean): Boolean = !isGroupSummary

    /** Trims and caps text kept in the log. */
    fun clip(text: CharSequence?, max: Int = 400): String? {
        val trimmed = text?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (trimmed.length <= max) trimmed else trimmed.take(max - 1).trimEnd() + "…"
    }
}
