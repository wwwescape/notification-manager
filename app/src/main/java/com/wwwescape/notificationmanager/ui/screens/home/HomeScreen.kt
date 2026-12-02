package com.wwwescape.notificationmanager.ui.screens.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.data.engine.SummaryNotifier
import com.wwwescape.notificationmanager.data.rules.Rule
import com.wwwescape.notificationmanager.data.rules.Schedule
import com.wwwescape.notificationmanager.service.MuteListenerService
import com.wwwescape.notificationmanager.ui.MainViewModel
import com.wwwescape.notificationmanager.ui.components.AppIconRow
import com.wwwescape.notificationmanager.ui.components.PermissionCard
import com.wwwescape.notificationmanager.ui.components.SectionLabel
import com.wwwescape.notificationmanager.ui.components.StaggeredEntrance
import com.wwwescape.notificationmanager.ui.components.rememberNow
import com.wwwescape.notificationmanager.ui.theme.PillShape
import com.wwwescape.notificationmanager.util.Access
import com.wwwescape.notificationmanager.util.RuleText
import java.time.ZoneId

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onEditRule: (String) -> Unit,
    onNewRule: () -> Unit,
    onNewWorkRule: () -> Unit,
    onOpenLog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val held by viewModel.held.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val now = rememberNow()
    val zone = ZoneId.systemDefault()

    var hasAccess by remember { mutableStateOf(MuteListenerService.hasAccess(context)) }
    var canNotify by remember { mutableStateOf(SummaryNotifier.canNotify(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasAccess = MuteListenerService.hasAccess(context)
        canNotify = SummaryNotifier.canNotify(context)
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        canNotify = it
    }
    var durationFor by remember { mutableStateOf<Rule?>(null) }

    val active = rules.filter { Schedule.isActive(it, now, zone) }
    val mutedApps = active.flatMap { it.packages }.toSet()
    val headline = if (mutedApps.isNotEmpty()) {
        pluralStringResource(R.plurals.hero_muting_apps, mutedApps.size, mutedApps.size)
    } else {
        stringResource(R.string.hero_all_on)
    }
    val detail = heroDetail(rules, active, now, zone, hasRules = rules.isNotEmpty())

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.TopCenter)
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hero") {
                StatusHero(
                    mutingApps = mutedApps.size,
                    headline = headline,
                    detail = detail,
                    heldCount = held.size,
                    onOpenLog = onOpenLog,
                )
            }
            if (!hasAccess) {
                item(key = "access") {
                    PermissionCard(
                        icon = Icons.Rounded.NotificationsActive,
                        title = stringResource(R.string.access_card_title),
                        body = stringResource(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) R.string.access_card_body_restricted else R.string.access_card_body,
                        ),
                        action = stringResource(R.string.access_card_action),
                        onClick = { Access.openNotificationAccess(context) },
                    )
                }
            } else if (settings.blocking.summaryOnEnd && !canNotify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item(key = "notify") {
                    PermissionCard(
                        icon = Icons.Rounded.NotificationsActive,
                        title = stringResource(R.string.notify_card_title),
                        body = stringResource(R.string.notify_card_body),
                        action = stringResource(R.string.notify_card_action),
                        onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    )
                }
            }

            if (rules.isEmpty()) {
                item(key = "starter") { StarterCard(onNewWorkRule = onNewWorkRule, onNewRule = onNewRule) }
            } else {
                item(key = "label") { SectionLabel(stringResource(R.string.section_rules)) }
                itemsIndexed(rules, key = { _, rule -> rule.id }) { index, rule ->
                    StaggeredEntrance(index = index, key = rule.id) {
                        RuleCard(
                            rule = rule,
                            muting = rule in active,
                            status = RuleText.status(context, rule, now, zone),
                            onClick = { onEditRule(rule.id) },
                            onToggle = { on ->
                                when {
                                    !on -> viewModel.setEnabled(rule.id, false)
                                    // All its dates are over: switching it on would do nothing, so
                                    // open it to add new times instead.
                                    Schedule.isFinished(rule, System.currentTimeMillis(), zone) -> onEditRule(rule.id)
                                    rule.isScheduled -> viewModel.setEnabled(rule.id, true, rule.endsAt)
                                    else -> durationFor = rule
                                }
                            },
                        )
                    }
                }
            }
        }

        if (rules.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = onNewRule,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_new_rule)) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
            )
        }
    }

    durationFor?.let { rule ->
        MuteDurationSheet(
            ruleName = rule.name,
            onPick = { endsAt ->
                viewModel.setEnabled(rule.id, true, endsAt)
                durationFor = null
            },
            onDismiss = { durationFor = null },
        )
    }
}

/** Under the headline: when the current muting ends, or when the next one starts. */
@Composable
private fun heroDetail(rules: List<Rule>, active: List<Rule>, now: Long, zone: ZoneId, hasRules: Boolean): String? {
    val context = LocalContext.current
    if (active.isNotEmpty()) {
        val ends = active.map { it to Schedule.nextChange(it, now, zone) }
        val open = ends.filter { it.second == null }
        return if (open.isNotEmpty()) {
            stringResource(R.string.hero_until_off, open.first().first.name)
        } else {
            val (rule, at) = ends.minBy { it.second!! }
            stringResource(R.string.hero_until, rule.name, RuleText.moment(context, at!!, now, zone))
        }
    }
    val next = rules.filter { it.enabled }
        .mapNotNull { rule -> Schedule.nextChange(rule, now, zone)?.let { rule to it } }
        .minByOrNull { it.second }
    return when {
        next != null -> stringResource(R.string.hero_next, next.first.name, RuleText.moment(context, next.second, now, zone))
        hasRules -> stringResource(R.string.hero_hint_switch)
        else -> stringResource(R.string.hero_hint_start)
    }
}

@Composable
private fun RuleCard(
    rule: Rule,
    muting: Boolean,
    status: String,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = if (muting) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (rule.isScheduled) Icons.Rounded.Schedule else Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    Text(rule.name, style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (muting) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (rule.windows.isNotEmpty()) {
                    val context = LocalContext.current
                    Text(
                        text = rule.windows.joinToString("\n") { RuleText.window(context, it) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (rule.packages.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    AppIconRow(rule.packages.toList())
                }
            }
            Switch(checked = rule.enabled, onCheckedChange = onToggle, modifier = Modifier.padding(start = 12.dp))
        }
    }
}

@Composable
private fun StarterCard(onNewWorkRule: () -> Unit, onNewRule: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.WorkOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(R.string.starter_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            Text(
                stringResource(R.string.starter_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onNewWorkRule, shape = PillShape, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.starter_work))
            }
            OutlinedButton(onClick = onNewRule, shape = PillShape, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.starter_custom))
            }
        }
    }
}
