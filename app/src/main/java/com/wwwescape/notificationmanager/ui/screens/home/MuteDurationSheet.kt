package com.wwwescape.notificationmanager.ui.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.ui.components.DateTimePickerDialog
import com.wwwescape.notificationmanager.util.RuleText
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** How long an on-demand rule should mute: open-ended, a few hours, tomorrow morning, or a date. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MuteDurationSheet(
    ruleName: String,
    onPick: (endsAt: Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pickingDate by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val tomorrowMorning = LocalDate.now(zone).plusDays(1).atTime(LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli()

    if (pickingDate) {
        DateTimePickerDialog(
            initialMillis = LocalDate.now(zone).plusDays(7).atTime(LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli(),
            title = stringResource(R.string.duration_pick_title),
            onPicked = { at -> if (at > System.currentTimeMillis()) onPick(at) else onDismiss() },
            onDismiss = { pickingDate = false },
        )
        return
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                text = stringResource(R.string.duration_title, ruleName),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            Option(Icons.Rounded.AllInclusive, stringResource(R.string.duration_open), null) { onPick(null) }
            Option(Icons.Rounded.Timer, stringResource(R.string.duration_hour), RuleText.moment(context, now + HOUR, now, zone)) {
                onPick(System.currentTimeMillis() + HOUR)
            }
            Option(Icons.Rounded.HourglassBottom, stringResource(R.string.duration_4_hours), RuleText.moment(context, now + 4 * HOUR, now, zone)) {
                onPick(System.currentTimeMillis() + 4 * HOUR)
            }
            Option(Icons.Rounded.Bedtime, stringResource(R.string.duration_tomorrow), RuleText.moment(context, tomorrowMorning, now, zone)) {
                onPick(tomorrowMorning)
            }
            Option(Icons.Rounded.EditCalendar, stringResource(R.string.duration_date), stringResource(R.string.duration_date_hint)) {
                pickingDate = true
            }
        }
    }
}

@Composable
private fun Option(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        headlineContent = { Text(title) },
        supportingContent = if (subtitle != null) { { Text(subtitle) } } else null,
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0f)),
    )
}

private const val HOUR = 60L * 60 * 1000
