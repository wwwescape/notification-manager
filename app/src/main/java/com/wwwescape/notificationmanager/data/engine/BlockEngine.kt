package com.wwwescape.notificationmanager.data.engine

import android.content.Context
import com.wwwescape.notificationmanager.data.log.HeldLog
import com.wwwescape.notificationmanager.data.rules.RulesRepository
import com.wwwescape.notificationmanager.data.rules.Schedule
import com.wwwescape.notificationmanager.data.settings.SettingsRepository
import com.wwwescape.notificationmanager.service.MuteListenerService
import com.wwwescape.notificationmanager.widget.QuickToggleTileService
import com.wwwescape.notificationmanager.widget.StatusWidgetProvider
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Brings everything in line with the rules: runs after any rule change, at every alarm, on boot
 * and when the clock or time zone changes.
 *
 * Whether a notification is held never depends on this having run — the listener checks the
 * rules itself at the moment a notification arrives. This only handles what happens *at*
 * a transition: switching off rules whose end time has passed, hiding what was already showing
 * when a block starts, posting the summary when one ends, arming the next alarm, and refreshing
 * the tile and widget.
 */
object BlockEngine {

    /** Per-rule start time of the block in progress: `ruleId -> "since|ruleName"`. */
    private const val STATE_PREFS = "block_state"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    /** Fire-and-forget [reconcile] on a background thread. */
    fun reconcileAsync(context: Context) {
        val app = context.applicationContext
        scope.launch { reconcile(app) }
    }

    suspend fun reconcile(context: Context) = mutex.withLock {
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()

        // Timed rules whose end has passed, and scheduled rules whose dates are all over, switch
        // themselves off. The alarm for the end of the last date brings us here on time.
        RulesRepository.update(app) { rules ->
            rules.map { rule ->
                val endsAt = rule.endsAt
                val expired = endsAt != null && now >= endsAt
                if (rule.enabled && (expired || Schedule.isFinished(rule, now, zone))) {
                    rule.copy(enabled = false, endsAt = null)
                } else {
                    rule
                }
            }
        }
        val rules = RulesRepository.current(app)
        val settings = SettingsRepository.current(app).blocking
        val activeIds = rules.filter { Schedule.isActive(it, now, zone) }.map { it.id }.toSet()

        val prefs = app.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
        val previous = prefs.all.mapNotNull { (id, value) ->
            val parts = (value as? String)?.split('|', limit = 2) ?: return@mapNotNull null
            val since = parts[0].toLongOrNull() ?: return@mapNotNull null
            id to (since to parts.getOrElse(1) { "" })
        }.toMap()

        val started = activeIds - previous.keys
        val ended = previous.keys - activeIds
        prefs.edit().apply {
            started.forEach { id -> putString(id, "$now|${rules.first { it.id == id }.name}") }
            ended.forEach { remove(it) }
        }.apply()

        if (started.isNotEmpty()) MuteListenerService.sweep()

        if (settings.summaryOnEnd) {
            ended.forEach { id ->
                val (since, storedName) = previous.getValue(id)
                val held = HeldLog.heldSince(app, id, since)
                if (held.isNotEmpty()) {
                    val name = rules.find { it.id == id }?.name ?: storedName
                    SummaryNotifier.post(app, id, name, held)
                }
            }
        }

        HeldLog.prune(app, now, settings.retention.millis)
        AlarmScheduler.arm(app, Schedule.nextChange(rules, now, zone))
        QuickToggleTileService.requestUpdate(app)
        StatusWidgetProvider.updateAll(app)
    }

    /** When the block in progress for [ruleId] started, or null if it isn't muting. */
    fun activeSince(context: Context, ruleId: String): Long? =
        context.applicationContext.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
            .getString(ruleId, null)?.substringBefore('|')?.toLongOrNull()
}
