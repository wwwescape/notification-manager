package com.wwwescape.notificationmanager.ui.screens.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.data.engine.SummaryNotifier
import com.wwwescape.notificationmanager.data.settings.Retention
import com.wwwescape.notificationmanager.data.settings.ThemeContrast
import com.wwwescape.notificationmanager.service.MuteListenerService
import com.wwwescape.notificationmanager.util.Access
import com.wwwescape.notificationmanager.data.settings.ThemeMode
import com.wwwescape.notificationmanager.ui.components.NavigationRow
import com.wwwescape.notificationmanager.ui.components.ReadableWidth
import com.wwwescape.notificationmanager.ui.components.RowDivider
import com.wwwescape.notificationmanager.ui.components.SectionLabel
import com.wwwescape.notificationmanager.ui.components.SettingsGroupCard
import com.wwwescape.notificationmanager.ui.components.ToggleRow
import com.wwwescape.notificationmanager.ui.components.tvFocusable
import com.wwwescape.notificationmanager.util.openUrl

private const val PRIVACY_POLICY_URL = "https://www.ericppereira.co.in/apps/notification-manager/privacy-policy.html"

private enum class SettingsDialog { THEME, COLOR_THEME, CONTRAST, QUICK_RULE, RETENTION, FAQ }

@Composable
fun SettingsScreen(
    onNavigateToLicenses: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: "—"
    }
    val isDarkTheme = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val blocking = settings.blocking
    val quickRule = rules.find { it.id == blocking.quickRuleId } ?: rules.firstOrNull()
    var listenerAccess by remember { mutableStateOf(MuteListenerService.hasAccess(context)) }
    var canNotify by remember { mutableStateOf(SummaryNotifier.canNotify(context)) }
    var exactAlarms by remember { mutableStateOf(Access.canScheduleExactAlarms(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        listenerAccess = MuteListenerService.hasAccess(context)
        canNotify = SummaryNotifier.canNotify(context)
        exactAlarms = Access.canScheduleExactAlarms(context)
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canNotify = it }
    val onSummaryChanged: (Boolean) -> Unit = { on ->
        viewModel.setSummaryOnEnd(on)
        if (on && !canNotify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    ReadableWidth(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SectionLabel(stringResource(R.string.section_muting))
            SettingsGroupCard {
                NavigationRow(
                    icon = Icons.Rounded.ToggleOn,
                    title = stringResource(R.string.setting_quick_rule),
                    subtitle = quickRule?.name ?: stringResource(R.string.setting_quick_rule_none),
                    onClick = { if (rules.isNotEmpty()) dialog = SettingsDialog.QUICK_RULE },
                )
                RowDivider()
                ToggleRow(
                    icon = Icons.Rounded.Summarize,
                    title = stringResource(R.string.setting_summary),
                    subtitle = stringResource(R.string.setting_summary_subtitle),
                    checked = blocking.summaryOnEnd,
                    onCheckedChange = onSummaryChanged,
                )
                RowDivider()
                ToggleRow(
                    icon = Icons.AutoMirrored.Rounded.Notes,
                    title = stringResource(R.string.setting_save_text),
                    subtitle = stringResource(R.string.setting_save_text_subtitle),
                    checked = blocking.saveText,
                    onCheckedChange = viewModel::setSaveText,
                )
                RowDivider()
                NavigationRow(
                    icon = Icons.Rounded.History,
                    title = stringResource(R.string.setting_retention),
                    subtitle = blocking.retention.label(),
                    onClick = { dialog = SettingsDialog.RETENTION },
                )
            }

            SectionLabel(stringResource(R.string.section_access))
            SettingsGroupCard {
                NavigationRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = stringResource(R.string.setting_access_listener),
                    subtitle = stringResource(if (listenerAccess) R.string.access_granted else R.string.access_required),
                    trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = { Access.openNotificationAccess(context) },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    RowDivider()
                    NavigationRow(
                        icon = Icons.Rounded.Summarize,
                        title = stringResource(R.string.setting_access_notify),
                        subtitle = stringResource(if (canNotify) R.string.access_granted else R.string.access_optional_summary),
                        trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = {
                            if (canNotify) Access.openAppNotificationSettings(context)
                            else notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                    )
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    RowDivider()
                    NavigationRow(
                        icon = Icons.Rounded.Alarm,
                        title = stringResource(R.string.setting_access_alarms),
                        subtitle = stringResource(if (exactAlarms) R.string.access_granted else R.string.access_optional_alarms),
                        trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = { Access.openExactAlarmSettings(context) },
                    )
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !listenerAccess) {
                    RowDivider()
                    NavigationRow(
                        icon = Icons.Rounded.Info,
                        title = stringResource(R.string.setting_restricted),
                        subtitle = stringResource(R.string.setting_restricted_subtitle),
                        trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = { Access.openAppInfo(context) },
                    )
                }
            }

            SectionLabel(stringResource(R.string.section_appearance))
            SettingsGroupCard {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    ToggleRow(
                        icon = Icons.Rounded.Palette,
                        title = stringResource(R.string.setting_dynamic_color),
                        subtitle = stringResource(R.string.setting_dynamic_color_subtitle),
                        checked = settings.useDynamicColor,
                        onCheckedChange = viewModel::setDynamicColor,
                    )
                    RowDivider()
                }
                NavigationRow(
                    icon = Icons.Rounded.Palette,
                    title = stringResource(R.string.setting_color_theme),
                    subtitle = settings.colorTheme.label(),
                    onClick = { dialog = SettingsDialog.COLOR_THEME },
                )
                RowDivider()
                NavigationRow(
                    icon = Icons.Rounded.DarkMode,
                    title = stringResource(R.string.setting_theme),
                    subtitle = settings.themeMode.label(),
                    onClick = { dialog = SettingsDialog.THEME },
                )
                // Contrast/pure dark/absolute dark only affect dark theme — hidden entirely when the
                // effective theme (accounting for "System default" resolving to light) is light.
                if (isDarkTheme) {
                    RowDivider()
                    NavigationRow(
                        icon = Icons.Rounded.Contrast,
                        title = stringResource(R.string.setting_theme_contrast),
                        subtitle = settings.themeContrast.label(),
                        onClick = { dialog = SettingsDialog.CONTRAST },
                    )
                    RowDivider()
                    ToggleRow(
                        icon = Icons.Rounded.Brightness6,
                        title = stringResource(R.string.setting_pure_dark),
                        subtitle = stringResource(R.string.setting_pure_dark_subtitle),
                        checked = settings.pureDark,
                        onCheckedChange = viewModel::setPureDark,
                    )
                    RowDivider()
                    ToggleRow(
                        icon = Icons.Rounded.NightsStay,
                        title = stringResource(R.string.setting_absolute_dark),
                        subtitle = stringResource(R.string.setting_absolute_dark_subtitle),
                        checked = settings.absoluteDark,
                        onCheckedChange = viewModel::setAbsoluteDark,
                    )
                }
            }

            SectionLabel(stringResource(R.string.section_about))
            SettingsGroupCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusable(MaterialTheme.shapes.medium)
                        .padding(bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_app_icon),
                        contentDescription = null,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(20.dp)),
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Text(
                        text = stringResource(R.string.about_version, versionName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                RowDivider()
                Text(
                    text = stringResource(R.string.privacy_statement_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .tvFocusable(MaterialTheme.shapes.medium)
                        .padding(vertical = 8.dp),
                )
                RowDivider()
                NavigationRow(
                    icon = Icons.Rounded.QuestionAnswer,
                    title = stringResource(R.string.setting_faq),
                    subtitle = stringResource(R.string.setting_faq_subtitle),
                    onClick = { dialog = SettingsDialog.FAQ },
                )
                RowDivider()
                NavigationRow(
                    icon = Icons.Rounded.Shield,
                    title = stringResource(R.string.section_privacy_policy),
                    subtitle = null,
                    trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = { openUrl(context, PRIVACY_POLICY_URL) },
                )
                RowDivider()
                NavigationRow(
                    icon = Icons.Rounded.Code,
                    title = stringResource(R.string.section_open_source_licenses),
                    subtitle = stringResource(R.string.settings_row_licenses_subtitle),
                    onClick = onNavigateToLicenses,
                )
            }
        }
    }

    val dismiss = { dialog = null }
    when (dialog) {
        SettingsDialog.THEME -> SettingsPickerDialog(
            title = stringResource(R.string.setting_theme),
            options = ThemeMode.entries,
            selected = settings.themeMode,
            label = { it.label() },
            onSelect = viewModel::setThemeMode,
            onDismiss = dismiss,
        )
        SettingsDialog.COLOR_THEME -> ThemePickerDialog(
            selected = settings.colorTheme,
            onSelect = viewModel::setColorTheme,
            onDismiss = dismiss,
        )
        SettingsDialog.CONTRAST -> SettingsPickerDialog(
            title = stringResource(R.string.setting_theme_contrast),
            options = ThemeContrast.entries,
            selected = settings.themeContrast,
            label = { it.label() },
            onSelect = viewModel::setThemeContrast,
            onDismiss = dismiss,
        )
        SettingsDialog.QUICK_RULE -> SettingsPickerDialog(
            title = stringResource(R.string.setting_quick_rule),
            options = rules,
            selected = quickRule ?: rules.first(),
            label = { it.name },
            onSelect = { viewModel.setQuickRule(it.id) },
            onDismiss = dismiss,
        )
        SettingsDialog.RETENTION -> SettingsPickerDialog(
            title = stringResource(R.string.setting_retention),
            options = Retention.entries,
            selected = blocking.retention,
            label = { it.label() },
            onSelect = viewModel::setRetention,
            onDismiss = dismiss,
        )
        SettingsDialog.FAQ -> FaqDialog(onDismiss = dismiss)
        null -> Unit
    }
}
