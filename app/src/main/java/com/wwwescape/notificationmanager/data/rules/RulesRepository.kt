package com.wwwescape.notificationmanager.data.rules

import android.content.Context
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * The user's rules, kept in `files/rules.json` and shared by the app, the notification
 * listener, the Quick Settings tile and the widget, which all run in the same process.
 *
 * Reads come from memory; every change rewrites the (small) file. Call [BlockEngine.reconcile]
 * after a change so alarms, the tile and the widget follow.
 */
object RulesRepository {

    private const val FILE_NAME = "rules.json"
    private val lock = Any()
    @Volatile private var state: MutableStateFlow<List<Rule>>? = null

    fun rules(context: Context): StateFlow<List<Rule>> = flow(context).asStateFlow()

    fun current(context: Context): List<Rule> = flow(context).value

    fun find(context: Context, id: String): Rule? = current(context).find { it.id == id }

    fun newId(): String = UUID.randomUUID().toString()

    /** Adds [rule], or replaces the rule with the same id. */
    fun upsert(context: Context, rule: Rule) = update(context) { rules ->
        if (rules.any { it.id == rule.id }) rules.map { if (it.id == rule.id) rule else it } else rules + rule
    }

    fun delete(context: Context, id: String) = update(context) { rules -> rules.filterNot { it.id == id } }

    fun setEnabled(context: Context, id: String, enabled: Boolean, endsAt: Long? = null) = update(context) { rules ->
        rules.map { if (it.id == id) it.copy(enabled = enabled, endsAt = if (enabled) endsAt else null) else it }
    }

    fun update(context: Context, transform: (List<Rule>) -> List<Rule>) {
        synchronized(lock) {
            val flow = flow(context)
            val next = transform(flow.value)
            if (next == flow.value) return
            write(context, next)
            flow.value = next
        }
    }

    private fun flow(context: Context): MutableStateFlow<List<Rule>> {
        state?.let { return it }
        synchronized(lock) {
            state?.let { return it }
            return MutableStateFlow(read(context.applicationContext)).also { state = it }
        }
    }

    private fun file(context: Context) = File(context.applicationContext.filesDir, FILE_NAME)

    private fun read(context: Context): List<Rule> {
        val file = file(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { runCatching { array.getJSONObject(it).toRule() }.getOrNull() }
        }.getOrDefault(emptyList())
    }

    private fun write(context: Context, rules: List<Rule>) {
        val array = JSONArray()
        rules.forEach { array.put(it.toJson()) }
        // Write-then-rename, so a crash mid-write can't leave a half-written file behind.
        val target = file(context)
        val temp = File(target.parentFile, "$FILE_NAME.tmp")
        temp.writeText(array.toString())
        if (!temp.renameTo(target)) {
            target.delete()
            temp.renameTo(target)
        }
    }

    private fun Rule.toJson() = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("packages", JSONArray(packages.sorted()))
        put("enabled", enabled)
        endsAt?.let { put("endsAt", it) }
        put(
            "windows",
            JSONArray().also { array ->
                windows.forEach { window ->
                    array.put(
                        JSONObject().apply {
                            put("days", JSONArray(window.days.sorted().map { it.value }))
                            put("start", window.startMinute)
                            put("end", window.endMinute)
                            window.startDate?.let { put("from", it.toString()) }
                            window.lastDate?.let { put("to", it.toString()) }
                        },
                    )
                }
            },
        )
    }

    private fun JSONObject.toRule(): Rule {
        val packages = getJSONArray("packages").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
        val windows = optJSONArray("windows")?.let { a ->
            (0 until a.length()).map { i ->
                val w = a.getJSONObject(i)
                val days = w.getJSONArray("days").let { d -> (0 until d.length()).map { DayOfWeek.of(d.getInt(it)) }.toSet() }
                TimeWindow(
                    days = days,
                    startMinute = w.getInt("start"),
                    endMinute = w.getInt("end"),
                    startDate = w.optString("from").takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
                    endDate = w.optString("to").takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
                )
            }
        } ?: emptyList()
        return Rule(
            id = getString("id"),
            name = getString("name"),
            packages = packages,
            enabled = optBoolean("enabled", false),
            windows = windows,
            endsAt = if (has("endsAt")) getLong("endsAt") else null,
        )
    }
}
