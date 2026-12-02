package com.wwwescape.notificationmanager.data.log

import android.content.Context
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** One notification the app hid while a rule was muting its app. */
data class HeldNotification(
    val id: Long,
    val postedAt: Long,
    val packageName: String,
    val appLabel: String,
    /** Null when the user turned off "Save notification text". */
    val title: String?,
    val text: String?,
    val ruleId: String,
    val ruleName: String,
    /** The system's key for the notification, used to fold repeated updates into one entry. */
    val key: String,
)

/**
 * A private, on-device log of held notifications, newest first, in `files/held.json`. Never
 * backed up (see backup_rules.xml). Capped at [MAX_ENTRIES] and pruned to the retention period
 * set in Settings.
 */
object HeldLog {

    private const val FILE_NAME = "held.json"
    const val MAX_ENTRIES = 1000
    private const val WRITE_DELAY_MILLIS = 2_000L
    private val lock = Any()
    @Volatile private var state: MutableStateFlow<List<HeldNotification>>? = null
    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pendingWrite: Job? = null

    fun entries(context: Context): StateFlow<List<HeldNotification>> = flow(context).asStateFlow()

    fun current(context: Context): List<HeldNotification> = flow(context).value

    /**
     * Adds [entry]. Apps often re-post the same notification (a chat thread gaining a message,
     * a sync count ticking), so an entry with the same key, title and text is replaced instead of
     * repeated.
     */
    fun add(context: Context, entry: HeldNotification, retentionMillis: Long) = update(context) { entries ->
        val withoutDuplicate = entries.filterNot {
            it.key == entry.key && it.title == entry.title && it.text == entry.text
        }
        prune(listOf(entry) + withoutDuplicate, entry.postedAt, retentionMillis)
    }

    fun prune(context: Context, nowMillis: Long, retentionMillis: Long) = update(context) {
        prune(it, nowMillis, retentionMillis)
    }

    fun remove(context: Context, id: Long) = update(context) { entries -> entries.filterNot { it.id == id } }

    fun clear(context: Context) = update(context) { emptyList() }

    /** Entries a rule held since [sinceMillis] — the content of the end-of-block summary. */
    fun heldSince(context: Context, ruleId: String, sinceMillis: Long): List<HeldNotification> =
        current(context).filter { it.ruleId == ruleId && it.postedAt >= sinceMillis }

    private fun prune(entries: List<HeldNotification>, nowMillis: Long, retentionMillis: Long) =
        entries.filter { nowMillis - it.postedAt < retentionMillis }.take(MAX_ENTRIES)

    /**
     * Changes the in-memory log at once and saves it shortly after. A chatty app can post dozens
     * of notifications a minute during a block, and rewriting the whole file for each one is
     * needless disk and CPU work: the writes within [WRITE_DELAY_MILLIS] are saved together.
     */
    private fun update(context: Context, transform: (List<HeldNotification>) -> List<HeldNotification>) {
        synchronized(lock) {
            val flow = flow(context)
            val next = transform(flow.value)
            if (next == flow.value) return
            flow.value = next
            if (pendingWrite == null) {
                val app = context.applicationContext
                pendingWrite = writeScope.launch {
                    delay(WRITE_DELAY_MILLIS)
                    synchronized(lock) {
                        // Cleared before writing, under the lock: a change made after this point
                        // schedules a write of its own.
                        pendingWrite = null
                        write(app, flow.value)
                    }
                }
            }
        }
    }

    private fun flow(context: Context): MutableStateFlow<List<HeldNotification>> {
        state?.let { return it }
        synchronized(lock) {
            state?.let { return it }
            return MutableStateFlow(read(context.applicationContext)).also { state = it }
        }
    }

    private fun file(context: Context) = File(context.applicationContext.filesDir, FILE_NAME)

    private fun read(context: Context): List<HeldNotification> {
        val file = file(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { i ->
                runCatching {
                    val o = array.getJSONObject(i)
                    HeldNotification(
                        id = o.getLong("id"),
                        postedAt = o.getLong("postedAt"),
                        packageName = o.getString("pkg"),
                        appLabel = o.optString("app", o.getString("pkg")),
                        title = if (o.has("title")) o.getString("title") else null,
                        text = if (o.has("text")) o.getString("text") else null,
                        ruleId = o.getString("ruleId"),
                        ruleName = o.optString("ruleName"),
                        key = o.optString("key"),
                    )
                }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    private fun write(context: Context, entries: List<HeldNotification>) {
        val array = JSONArray()
        entries.forEach { e ->
            array.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("postedAt", e.postedAt)
                    put("pkg", e.packageName)
                    put("app", e.appLabel)
                    e.title?.let { put("title", it) }
                    e.text?.let { put("text", it) }
                    put("ruleId", e.ruleId)
                    put("ruleName", e.ruleName)
                    put("key", e.key)
                },
            )
        }
        val target = file(context)
        val temp = File(target.parentFile, "$FILE_NAME.tmp")
        temp.writeText(array.toString())
        if (!temp.renameTo(target)) {
            target.delete()
            temp.renameTo(target)
        }
    }
}
