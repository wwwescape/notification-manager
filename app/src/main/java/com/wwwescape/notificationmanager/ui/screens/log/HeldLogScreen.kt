package com.wwwescape.notificationmanager.ui.screens.log

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.data.log.HeldNotification
import com.wwwescape.notificationmanager.ui.MainViewModel
import com.wwwescape.notificationmanager.ui.components.AppIcon
import com.wwwescape.notificationmanager.ui.components.EmptyStateNotice
import com.wwwescape.notificationmanager.ui.components.MetaPill
import com.wwwescape.notificationmanager.ui.components.ReadableWidth
import com.wwwescape.notificationmanager.ui.components.SectionLabel
import com.wwwescape.notificationmanager.util.Access
import com.wwwescape.notificationmanager.util.RuleText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** What was held while muting, newest first, grouped by day and filterable by app. Tap to open the app. */
@Composable
fun HeldLogScreen(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val entries by viewModel.held.collectAsStateWithLifecycle()
    var appFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val zone = ZoneId.systemDefault()
    val locale = LocalConfiguration.current.locales[0]

    val apps = entries.groupBy { it.packageName }
        .map { (pkg, list) -> Triple(pkg, list.first().appLabel, list.size) }
        .sortedByDescending { it.third }
    val shown = entries.filter { appFilter == null || it.packageName == appFilter }
    val byDay = shown.groupBy { Instant.ofEpochMilli(it.postedAt).atZone(zone).toLocalDate() }
    val today = LocalDate.now(zone)
    val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)

    ReadableWidth(modifier = modifier) { LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (entries.isEmpty()) {
            item {
                EmptyStateNotice(
                    title = stringResource(R.string.log_empty_title),
                    body = stringResource(R.string.log_empty_body),
                    icon = Icons.Rounded.Inbox,
                )
            }
            return@LazyColumn
        }
        item {
            Text(
                pluralStringResource(R.plurals.log_summary, entries.size, entries.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        if (apps.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = appFilter == null,
                            onClick = { appFilter = null },
                            label = { Text(stringResource(R.string.log_filter_all)) },
                        )
                    }
                    items(apps, key = { it.first }) { (pkg, label, count) ->
                        FilterChip(
                            selected = appFilter == pkg,
                            onClick = { appFilter = if (appFilter == pkg) null else pkg },
                            label = { Text("$label · $count") },
                            leadingIcon = { AppIcon(pkg, size = 18.dp) },
                        )
                    }
                }
            }
        }
        byDay.forEach { (day, list) ->
            item(key = "day-$day") {
                SectionLabel(
                    when (day) {
                        today -> stringResource(R.string.log_today)
                        today.minusDays(1) -> stringResource(R.string.log_yesterday)
                        else -> day.format(dateFormat)
                    },
                )
            }
            items(list, key = { it.id }) { entry ->
                HeldCard(entry, onClick = { Access.openApp(context, entry.packageName) })
            }
        }
    } }
}

@Composable
private fun HeldCard(entry: HeldNotification, onClick: () -> Unit) {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            AppIcon(entry.packageName, size = 36.dp)
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        entry.appLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        RuleText.clock(context, Instant.ofEpochMilli(entry.postedAt).atZone(ZoneId.systemDefault()).let { it.hour * 60 + it.minute }),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                entry.title?.let {
                    Text(it, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                entry.text?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (entry.title == null && entry.text == null) {
                    Text(
                        stringResource(R.string.log_text_not_saved),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MetaPill(entry.ruleName, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}
