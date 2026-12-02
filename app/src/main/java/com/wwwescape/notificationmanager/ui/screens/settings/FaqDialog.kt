package com.wwwescape.notificationmanager.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.ui.components.tvFocusable

private val FAQ = listOf(
    R.string.faq_q_how to R.string.faq_a_how,
    R.string.faq_q_sound to R.string.faq_a_sound,
    R.string.faq_q_calls to R.string.faq_a_calls,
    R.string.faq_q_work to R.string.faq_a_work,
    R.string.faq_q_restricted to R.string.faq_a_restricted,
    R.string.faq_q_lost to R.string.faq_a_lost,
    R.string.faq_q_timing to R.string.faq_a_timing,
    R.string.faq_q_dnd to R.string.faq_a_dnd,
)

/** Straight answers to what people wonder about muting other apps — including its limits. */
@Composable
fun FaqDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.setting_faq)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                FAQ.forEach { (q, a) ->
                    // Each answer takes focus on TV, so the remote can scroll through them all.
                    Column(modifier = Modifier.tvFocusable(MaterialTheme.shapes.small)) {
                        Text(stringResource(q), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(a),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}
