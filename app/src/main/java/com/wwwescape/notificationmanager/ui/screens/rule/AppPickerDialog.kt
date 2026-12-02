package com.wwwescape.notificationmanager.ui.screens.rule

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.data.rules.SUGGESTED_WORK_PACKAGES
import com.wwwescape.notificationmanager.ui.components.AppIcon
import com.wwwescape.notificationmanager.ui.components.MetaPill
import com.wwwescape.notificationmanager.ui.components.SectionLabel
import com.wwwescape.notificationmanager.util.AppEntry
import com.wwwescape.notificationmanager.util.AppLabels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Full-screen, searchable list of installed apps, with known work apps listed first. */
@Composable
fun AppPickerDialog(
    selected: Set<String>,
    onDone: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val apps by produceState<List<AppEntry>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { AppLabels.launchableApps(context) }
    }
    var picked by remember { mutableStateOf(selected) }
    var query by rememberSaveable { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_cancel))
                    }
                    Text(
                        stringResource(R.string.picker_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { onDone(picked) }) {
                        Text(stringResource(R.string.picker_done, picked.size))
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text(stringResource(R.string.picker_search)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
                val list = apps
                if (list == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    val filtered = list.filter {
                        query.isBlank() || it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
                    }
                    val work = filtered.filter { it.packageName in SUGGESTED_WORK_PACKAGES }
                    val rest = filtered - work.toSet()
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        if (work.isNotEmpty()) {
                            item { Header(stringResource(R.string.picker_section_work)) }
                            items(work, key = { "w" + it.packageName }) { app ->
                                AppRow(app, app.packageName in picked) { picked = picked.toggle(app.packageName) }
                            }
                            item { Header(stringResource(R.string.picker_section_all)) }
                        }
                        items(rest, key = { it.packageName }) { app ->
                            AppRow(app, app.packageName in picked) { picked = picked.toggle(app.packageName) }
                        }
                    }
                }
            }
        }
    }
}

private fun Set<String>.toggle(pkg: String) = if (pkg in this) this - pkg else this + pkg

@Composable
private fun Header(text: String) {
    Box(modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp)) { SectionLabel(text) }
}

@Composable
private fun AppRow(app: AppEntry, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AppIcon(app.packageName)
        Column(modifier = Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.bodyLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (app.inWorkProfile) MetaPill(stringResource(R.string.picker_work_profile))
            }
        }
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
    }
}
