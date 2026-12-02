package com.wwwescape.notificationmanager.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.wwwescape.notificationmanager.data.engine.BlockEngine
import com.wwwescape.notificationmanager.data.log.HeldLog
import com.wwwescape.notificationmanager.data.log.HeldNotification
import com.wwwescape.notificationmanager.data.rules.RulesRepository
import com.wwwescape.notificationmanager.data.rules.Schedule
import com.wwwescape.notificationmanager.data.settings.SettingsRepository
import com.wwwescape.notificationmanager.util.AppLabels
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The part that actually mutes: Android hands every posted notification to this listener (once
 * the user grants Notification access), and it removes the ones a muting rule covers and logs
 * them.
 *
 * Android has already started the notification's sound or vibration by the time a listener
 * sees it, so a held notification may still make a brief sound — see the in-app Q&A.
 */
class MuteListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        instance = this
        BlockEngine.reconcileAsync(this)
        sweepActive()
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        handle(sbn)
    }

    /** Applies the rules to everything already in the shade — when a block starts. */
    fun sweepActive() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        active.forEach(::handle)
    }

    private fun handle(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return
        val flags = notification.flags
        if (!NotificationFilter.canHold(
                packageName = sbn.packageName,
                ownPackage = packageName,
                isOngoing = flags and Notification.FLAG_ONGOING_EVENT != 0,
                isForegroundService = flags and Notification.FLAG_FOREGROUND_SERVICE != 0,
                isClearable = sbn.isClearable,
            )
        ) return

        val rule = Schedule.rulesMuting(
            sbn.packageName,
            RulesRepository.current(this),
            System.currentTimeMillis(),
            ZoneId.systemDefault(),
        ).firstOrNull() ?: return

        runCatching { cancelNotification(sbn.key) }

        if (!NotificationFilter.shouldLog(flags and Notification.FLAG_GROUP_SUMMARY != 0)) return
        val extras = notification.extras
        scope.launch {
            val settings = SettingsRepository.current(applicationContext).blocking
            HeldLog.add(
                applicationContext,
                HeldNotification(
                    id = nextId(sbn.postTime),
                    postedAt = sbn.postTime,
                    packageName = sbn.packageName,
                    appLabel = AppLabels.label(applicationContext, sbn.packageName, sbn.user),
                    title = if (settings.saveText) NotificationFilter.clip(extras.title()) else null,
                    text = if (settings.saveText) NotificationFilter.clip(extras.body()) else null,
                    ruleId = rule.id,
                    ruleName = rule.name,
                    key = sbn.key,
                ),
                settings.retention.millis,
            )
        }
    }

    private fun Bundle.title(): CharSequence? =
        getCharSequence(Notification.EXTRA_CONVERSATION_TITLE) ?: getCharSequence(Notification.EXTRA_TITLE)

    /** The latest message of a chat, else the expanded text, else the one-line text. */
    @Suppress("DEPRECATION")
    private fun Bundle.body(): CharSequence? {
        val messages = getParcelableArray(Notification.EXTRA_MESSAGES)
        val latest = messages?.lastOrNull() as? Bundle
        if (latest != null) {
            val text = latest.getCharSequence("text")
            val sender = latest.getCharSequence("sender")
            if (text != null) return if (sender != null) "$sender: $text" else text
        }
        return getCharSequence(Notification.EXTRA_BIG_TEXT) ?: getCharSequence(Notification.EXTRA_TEXT)
    }

    companion object {
        @Volatile private var instance: MuteListenerService? = null
        private val lastId = AtomicLong(0)

        /** Unique, roughly time-ordered ids. */
        private fun nextId(base: Long): Long = lastId.updateAndGet { maxOf(it + 1, base * 1000) }

        fun sweep() {
            instance?.sweepActive()
        }

        fun component(context: Context) = ComponentName(context, MuteListenerService::class.java)

        fun hasAccess(context: Context): Boolean =
            context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

        /** Asks Android to reconnect the listener, e.g. after it was killed. */
        fun rebind(context: Context) {
            if (hasAccess(context)) {
                runCatching { NotificationListenerService.requestRebind(component(context)) }
            }
        }
    }
}
