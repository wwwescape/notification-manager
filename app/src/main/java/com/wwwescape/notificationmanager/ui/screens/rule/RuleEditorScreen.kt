package com.wwwescape.notificationmanager.ui.screens.rule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.data.rules.Rule
import com.wwwescape.notificationmanager.data.rules.RulesRepository
import com.wwwescape.notificationmanager.data.rules.Schedule
import com.wwwescape.notificationmanager.data.rules.TimeWindow
import com.wwwescape.notificationmanager.ui.MainViewModel
import com.wwwescape.notificationmanager.ui.components.AppIcon
import com.wwwescape.notificationmanager.ui.components.DateTimePickerDialog
import com.wwwescape.notificationmanager.ui.components.NavigationRow
import com.wwwescape.notificationmanager.ui.components.ReadableWidth
import com.wwwescape.notificationmanager.ui.components.RowDivider
import com.wwwescape.notificationmanager.ui.components.SectionLabel
import com.wwwescape.notificationmanager.ui.components.SettingsGroupCard
import com.wwwescape.notificationmanager.ui.components.ToggleRow
import com.wwwescape.notificationmanager.ui.theme.PillShape
import com.wwwescape.notificationmanager.util.AppLabels
import com.wwwescape.notificationmanager.util.RuleText
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

const val NEW_RULE = "new"
const val NEW_WORK_RULE = "work"

/** Weeknights and weekends: the usual out-of-hours shape, offered as the first window. */
private val DEFAULT_WINDOW = TimeWindow((1..5).map { DayOfWeek.of(it) }.toSet(), 18 * 60, 9 * 60)

@Composable
fun RuleEditorScreen(
    ruleId: String,
    viewModel: MainViewModel,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val initial by produceState<Rule?>(initialValue = null, ruleId) {
        value = when (ruleId) {
            NEW_WORK_RULE -> viewModel.workAppsDraft()
            NEW_RULE -> Rule(id = RulesRepository.newId(), name = "", packages = emptySet(), enabled = true)
            else -> RulesRepository.find(context, ruleId)
        }
    }
    val start = initial
    if (start == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val isNew = ruleId == NEW_RULE || ruleId == NEW_WORK_RULE
    Editor(start, isNew, viewModel, onDone, modifier)
}

private enum class EditorDialog { APPS, ENDS, DELETE }

@Composable
private fun Editor(start: Rule, isNew: Boolean, viewModel: MainViewModel, onDone: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(start.name) }
    var packages by remember { mutableStateOf(start.packages) }
    var scheduled by remember { mutableStateOf(start.isScheduled) }
    var windows by remember { mutableStateOf(start.windows) }
    var enabled by remember { mutableStateOf(start.enabled) }
    var endsAt by remember { mutableStateOf(start.endsAt) }
    var dialog by remember { mutableStateOf<EditorDialog?>(null) }
    // Index of the window being edited; windows.size means a new one.
    var editingWindow by remember { mutableStateOf<Int?>(null) }
    val defaultName = stringResource(R.string.rule_default_name)

    ReadableWidth(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.editor_name)) },
                placeholder = { Text(defaultName) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            )

            SectionLabel(stringResource(R.string.editor_section_apps))
            SettingsGroupCard {
                packages.sortedBy { AppLabels.label(context, it).lowercase() }.forEach { pkg ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(pkg, size = 36.dp)
                        Text(
                            AppLabels.label(context, pkg),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f).padding(start = 12.dp),
                        )
                        IconButton(onClick = { packages = packages - pkg }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_remove))
                        }
                    }
                }
                if (packages.isNotEmpty()) RowDivider()
                NavigationRow(
                    icon = Icons.Rounded.Apps,
                    title = stringResource(if (packages.isEmpty()) R.string.editor_choose_apps else R.string.editor_change_apps),
                    subtitle = if (packages.isEmpty()) stringResource(R.string.editor_choose_apps_hint) else null,
                    onClick = { dialog = EditorDialog.APPS },
                )
            }

            SectionLabel(stringResource(R.string.editor_section_when))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !scheduled,
                    onClick = { scheduled = false },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    icon = { SegmentedButtonDefaults.Icon(!scheduled) { Icon(Icons.Rounded.PowerSettingsNew, null, Modifier.size(18.dp)) } },
                ) { Text(stringResource(R.string.editor_mode_demand)) }
                SegmentedButton(
                    selected = scheduled,
                    onClick = {
                        scheduled = true
                        // Nothing to show yet: go straight to adding the first times.
                        if (windows.isEmpty()) editingWindow = 0
                    },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    icon = { SegmentedButtonDefaults.Icon(scheduled) { Icon(Icons.Rounded.Schedule, null, Modifier.size(18.dp)) } },
                ) { Text(stringResource(R.string.editor_mode_schedule)) }
            }
            Text(
                stringResource(if (scheduled) R.string.editor_mode_schedule_hint else R.string.editor_mode_demand_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            if (scheduled) {
                val now = System.currentTimeMillis()
                val zone = ZoneId.systemDefault()
                SettingsGroupCard {
                    // Ended dates sink to the bottom, dimmed; they open read-only.
                    Schedule.pastLast(windows, now, zone).forEach { (index, window) ->
                        val past = Schedule.hasEnded(window, now, zone)
                        NavigationRow(
                            icon = if (window.isDated) Icons.Rounded.Event else Icons.Rounded.EventRepeat,
                            title = RuleText.occurs(context, window),
                            subtitle = if (past) {
                                stringResource(R.string.editor_window_past, RuleText.times(context, window))
                            } else {
                                RuleText.times(context, window)
                            },
                            onClick = { editingWindow = index },
                            modifier = if (past) Modifier.alpha(0.6f) else Modifier,
                        )
                        RowDivider()
                    }
                    NavigationRow(
                        icon = Icons.Rounded.Add,
                        title = stringResource(R.string.editor_add_window),
                        subtitle = null,
                        onClick = { editingWindow = windows.size },
                    )
                }
                if (windows.isNotEmpty() && windows.all { Schedule.hasEnded(it, now, zone) }) {
                    Text(
                        stringResource(R.string.editor_all_past),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }

            SettingsGroupCard {
                ToggleRow(
                    icon = Icons.Rounded.PowerSettingsNew,
                    title = stringResource(R.string.editor_enabled),
                    subtitle = stringResource(if (scheduled) R.string.editor_enabled_schedule else R.string.editor_enabled_demand),
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                )
                // Dates end by themselves; an end time only matters for weekly or on-demand muting.
                if (!scheduled || windows.any { !it.isDated }) {
                RowDivider()
                NavigationRow(
                    icon = Icons.Rounded.EventBusy,
                    title = stringResource(R.string.editor_ends),
                    subtitle = endsAt?.let { stringResource(R.string.editor_ends_at, RuleText.moment(context, it)) }
                        ?: stringResource(R.string.editor_ends_never),
                    onClick = { dialog = EditorDialog.ENDS },
                )
                }
            }

            val canSave = packages.isNotEmpty() && (!scheduled || windows.isNotEmpty())
            Button(
                onClick = {
                    viewModel.save(
                        start.copy(
                            name = name.trim().ifEmpty { defaultName },
                            packages = packages,
                            windows = if (scheduled) {
                                Schedule.pastLast(windows, System.currentTimeMillis(), ZoneId.systemDefault()).map { it.value }
                            } else {
                                emptyList()
                            },
                            enabled = enabled,
                            endsAt = endsAt?.takeIf {
                                it > System.currentTimeMillis() && (!scheduled || windows.any { w -> !w.isDated })
                            },
                        ),
                    )
                    onDone()
                },
                enabled = canSave,
                shape = PillShape,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.action_save)) }
            if (!isNew) {
                OutlinedButton(
                    onClick = { dialog = EditorDialog.DELETE },
                    shape = PillShape,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.action_delete_rule)) }
            }
        }
    }

    when (dialog) {
        EditorDialog.APPS -> AppPickerDialog(
            selected = packages,
            onDone = { packages = it; dialog = null },
            onDismiss = { dialog = null },
        )
        EditorDialog.ENDS -> EndsDialog(
            hasEnd = endsAt != null,
            onPick = { endsAt = it; dialog = null },
            onClear = { endsAt = null; dialog = null },
            onDismiss = { dialog = null },
        )
        EditorDialog.DELETE -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.delete_title, name.ifBlank { defaultName })) },
            text = { Text(stringResource(R.string.delete_body)) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(start.id); dialog = null; onDone() }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
        null -> Unit
    }

    editingWindow?.let { index ->
        val isNewWindow = index >= windows.size
        val existing = windows.getOrNull(index)
        WindowSheet(
            initial = existing ?: DEFAULT_WINDOW,
            isNew = isNewWindow,
            readOnly = existing != null && Schedule.hasEnded(existing, System.currentTimeMillis(), ZoneId.systemDefault()),
            onSave = { window ->
                windows = if (isNewWindow) windows + window else windows.toMutableList().also { it[index] = window }
                editingWindow = null
            },
            onDelete = if (isNewWindow) null else ({
                windows = windows.filterIndexed { i, _ -> i != index }
                editingWindow = null
            }),
            onDismiss = { editingWindow = null },
        )
    }
}

/** Pick when the rule switches itself off, or remove that end. */
@Composable
private fun EndsDialog(hasEnd: Boolean, onPick: (Long) -> Unit, onClear: () -> Unit, onDismiss: () -> Unit) {
    val zone = ZoneId.systemDefault()
    var picking by remember { mutableStateOf(!hasEnd) }
    if (picking) {
        DateTimePickerDialog(
            initialMillis = LocalDate.now(zone).plusDays(7).atTime(LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli(),
            title = stringResource(R.string.editor_ends),
            onPicked = onPick,
            onDismiss = onDismiss,
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.editor_ends)) },
            text = { Text(stringResource(R.string.editor_ends_body)) },
            confirmButton = { TextButton(onClick = { picking = true }) { Text(stringResource(R.string.editor_ends_change)) } },
            dismissButton = { TextButton(onClick = onClear) { Text(stringResource(R.string.editor_ends_clear)) } },
        )
    }
}
