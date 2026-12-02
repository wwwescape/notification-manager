package com.wwwescape.notificationmanager.ui.screens.rule

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.data.rules.TimeWindow
import com.wwwescape.notificationmanager.ui.components.TimePickerDialog
import com.wwwescape.notificationmanager.ui.theme.PillShape
import com.wwwescape.notificationmanager.util.RuleText
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields

private enum class Repeat { WEEKLY, DATES }
private enum class Picking { START, END, DATES }

private val WEEKDAYS = (1..5).map { DayOfWeek.of(it) }.toSet()
private val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
private val EVERY_DAY = DayOfWeek.values().toSet()

/**
 * Adds or edits one window, top to bottom in the order people decide: repeat weekly or on
 * specific dates → which days → all day or which hours → a live summary → save.
 *
 * [readOnly] is for dates that have passed: everything is shown as it was, nothing can be
 * changed, and the buttons stay — Remove deletes it, Done and Cancel just close.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WindowSheet(
    initial: TimeWindow,
    isNew: Boolean,
    readOnly: Boolean = false,
    onSave: (TimeWindow) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LocalDate.now() }
    var repeat by remember { mutableStateOf(if (initial.isDated) Repeat.DATES else Repeat.WEEKLY) }
    var days by remember { mutableStateOf(initial.days.ifEmpty { WEEKDAYS }) }
    var firstDate by remember { mutableStateOf(initial.startDate ?: today) }
    var lastDate by remember { mutableStateOf(initial.lastDate ?: initial.startDate ?: today) }
    var allDay by remember { mutableStateOf(initial.isAllDay) }
    // Remember the hours while "All day" is on, so switching it off brings them back.
    var start by remember { mutableIntStateOf(if (initial.isAllDay) 9 * 60 else initial.startMinute) }
    var end by remember { mutableIntStateOf(if (initial.isAllDay) 17 * 60 else initial.endMinute) }
    var picking by remember { mutableStateOf<Picking?>(null) }

    val window = TimeWindow(
        days = if (repeat == Repeat.WEEKLY) days else emptySet(),
        startMinute = if (allDay) 0 else start,
        endMinute = if (allDay) 0 else end,
        startDate = if (repeat == Repeat.DATES) firstDate else null,
        endDate = if (repeat == Repeat.DATES) lastDate else null,
    )
    val valid = repeat == Repeat.DATES || days.isNotEmpty()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(
                    when {
                        readOnly -> R.string.window_past_title
                        isNew -> R.string.window_add_title
                        else -> R.string.window_edit_title
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
            )
            if (readOnly) {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Text(
                            stringResource(R.string.window_past_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = repeat == Repeat.WEEKLY,
                    onClick = { repeat = Repeat.WEEKLY },
                    enabled = !readOnly,
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    icon = { SegmentedButtonDefaults.Icon(repeat == Repeat.WEEKLY) { Icon(Icons.Rounded.EventRepeat, null, Modifier.size(18.dp)) } },
                ) { Text(stringResource(R.string.window_repeat_weekly)) }
                SegmentedButton(
                    selected = repeat == Repeat.DATES,
                    onClick = {
                        if (repeat != Repeat.DATES && isNew && !allDay) allDay = true
                        repeat = Repeat.DATES
                    },
                    enabled = !readOnly,
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    icon = { SegmentedButtonDefaults.Icon(repeat == Repeat.DATES) { Icon(Icons.Rounded.Event, null, Modifier.size(18.dp)) } },
                ) { Text(stringResource(R.string.window_repeat_dates)) }
            }

            AnimatedContent(
                targetState = repeat,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "repeat",
            ) { mode ->
                when (mode) {
                    Repeat.WEEKLY -> WeeklyDays(days = days, enabled = !readOnly, onChange = { days = it })
                    Repeat.DATES -> DatesPicker(
                        first = firstDate,
                        last = lastDate,
                        today = today,
                        enabled = !readOnly,
                        onChange = { a, b -> firstDate = a; lastDate = b },
                        onOpenCalendar = { picking = Picking.DATES },
                    )
                }
            }

            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !readOnly) { allDay = !allDay }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.window_all_day), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = allDay, onCheckedChange = { allDay = it }, enabled = !readOnly)
                }
                AnimatedVisibility(visible = !allDay, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TimeTile(
                            label = stringResource(R.string.window_from),
                            minute = start,
                            note = null,
                            onClick = { if (!readOnly) picking = Picking.START },
                            modifier = Modifier.weight(1f),
                        )
                        TimeTile(
                            label = stringResource(R.string.window_until),
                            minute = end,
                            note = when {
                                end == start -> stringResource(R.string.window_same_time)
                                end < start -> stringResource(R.string.window_next_day_short)
                                else -> null
                            },
                            onClick = { if (!readOnly) picking = Picking.END },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Summary(window = window, valid = valid)

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.action_remove), color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = { if (readOnly) onDismiss() else onSave(window) },
                    enabled = valid || readOnly,
                    shape = PillShape,
                    modifier = Modifier.padding(start = 8.dp),
                ) { Text(stringResource(R.string.action_done)) }
            }
        }
    }

    when (picking) {
        Picking.START -> TimePickerDialog(
            title = stringResource(R.string.window_from),
            initialMinute = start,
            onPicked = { start = it; picking = null },
            onDismiss = { picking = null },
        )
        Picking.END -> TimePickerDialog(
            title = stringResource(R.string.window_until),
            initialMinute = end,
            onPicked = { end = it; picking = null },
            onDismiss = { picking = null },
        )
        Picking.DATES -> DateRangeDialog(
            first = firstDate,
            last = lastDate,
            today = today,
            onPicked = { a, b -> firstDate = a; lastDate = b; picking = null },
            onDismiss = { picking = null },
        )
        null -> Unit
    }
}

/** Seven round day toggles in the locale's week order, plus the common presets. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklyDays(days: Set<DayOfWeek>, enabled: Boolean, onChange: (Set<DayOfWeek>) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    val week = (0L until 7L).map { firstDay.plus(it) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            week.forEach { day ->
                val on = day in days
                val name = day.getDisplayName(TextStyle.FULL, locale)
                FilledTonalIconToggleButton(
                    checked = on,
                    onCheckedChange = { onChange(if (on) days - day else days + day) },
                    enabled = enabled,
                    colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    shape = CircleShape,
                    modifier = Modifier.size(42.dp).semantics { contentDescription = name },
                ) {
                    Text(day.getDisplayName(TextStyle.NARROW, locale), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        if (enabled) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Preset(stringResource(R.string.days_weekdays), days == WEEKDAYS) { onChange(WEEKDAYS) }
            Preset(stringResource(R.string.days_weekends), days == WEEKEND) { onChange(WEEKEND) }
            Preset(stringResource(R.string.days_every_day), days == EVERY_DAY) { onChange(EVERY_DAY) }
        }
        if (days.isEmpty()) {
            Text(
                stringResource(R.string.window_pick_days),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** The chosen day or range, which opens the calendar, plus quick picks. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DatesPicker(
    first: LocalDate,
    last: LocalDate,
    today: LocalDate,
    enabled: Boolean,
    onChange: (LocalDate, LocalDate) -> Unit,
    onOpenCalendar: () -> Unit,
) {
    val context = LocalContext.current
    val count = (ChronoUnit.DAYS.between(first, last) + 1).toInt()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled, onClick = onOpenCalendar)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Event, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Column(modifier = Modifier.weight(1f).padding(start = 16.dp)) {
                    Text(
                        RuleText.dates(context, first, last),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        pluralStringResource(R.plurals.window_day_count, count, count),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (enabled) {
                    Text(
                        stringResource(R.string.window_change_dates),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        val tomorrow = today.plusDays(1)
        val saturday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
        val weekEnd = today.plusDays(6)
        if (enabled) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Preset(stringResource(R.string.dates_today), first == today && last == today) { onChange(today, today) }
            Preset(stringResource(R.string.dates_tomorrow), first == tomorrow && last == tomorrow) { onChange(tomorrow, tomorrow) }
            Preset(stringResource(R.string.dates_weekend), first == saturday && last == saturday.plusDays(1)) {
                onChange(saturday, saturday.plusDays(1))
            }
            Preset(stringResource(R.string.dates_next_7), first == today && last == weekEnd) { onChange(today, weekEnd) }
        }
    }
}

@Composable
private fun Preset(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) }, shape = PillShape)
}

@Composable
private fun TimeTile(label: String, minute: Int, note: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(RuleText.clock(context, minute), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(
                note ?: " ",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A plain-language preview of what the window will do. */
@Composable
private fun Summary(window: TimeWindow, valid: Boolean) {
    val context = LocalContext.current
    if (!valid) return
    val note = when {
        window.isDated && window.startDate != window.lastDate && window.isAllDay -> stringResource(R.string.window_note_range_all_day)
        window.isDated && window.startDate != window.lastDate -> stringResource(R.string.window_note_range_hours)
        else -> null
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.padding(start = 12.dp)) {
            Text(
                stringResource(R.string.window_summary, RuleText.window(context, window)),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Calendar for a single day (tap once and confirm) or a range (tap two days). Today is selectable. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRangeDialog(
    first: LocalDate,
    last: LocalDate,
    today: LocalDate,
    onPicked: (LocalDate, LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    // The picker works in UTC midnights.
    fun LocalDate.utc() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    fun Long.date() = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = maxOf(first, today).utc(),
        initialSelectedEndDateMillis = if (last > first && last >= today) last.utc() else null,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = !utcTimeMillis.date().isBefore(today)
            override fun isSelectableYear(year: Int): Boolean = year >= today.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedStartDateMillis?.date()?.let { a ->
                        onPicked(a, state.selectedEndDateMillis?.date() ?: a)
                    }
                },
                enabled = state.selectedStartDateMillis != null,
            ) { Text(stringResource(R.string.action_done)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DateRangePicker(
            state = state,
            title = {
                Text(
                    stringResource(R.string.window_calendar_title),
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp),
                )
            },
            showModeToggle = false,
            modifier = Modifier.weight(1f),
        )
    }
}
