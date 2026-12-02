package com.wwwescape.notificationmanager.ui.screens.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.ui.theme.PillShape

/**
 * The top of the home screen: a bell that settles into a slow, breathing "paused" state with
 * ripples while anything is muting, the headline, and how many notifications are held.
 */
@Composable
fun StatusHero(
    mutingApps: Int,
    headline: String,
    detail: String?,
    heldCount: Int,
    onOpenLog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val muting = mutingApps > 0
    val container by animateColorAsState(
        if (muting) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        tween(600),
        label = "heroContainer",
    )
    val onContainer = if (muting) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = container, contentColor = onContainer),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BellOrb(muting = muting)
            AnimatedContent(
                targetState = headline,
                transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
                label = "headline",
            ) { text ->
                Text(text, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            }
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = onContainer.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                )
            }
            if (heldCount > 0) {
                AssistChip(
                    onClick = onOpenLog,
                    label = { Text(pluralStringResource(R.plurals.hero_held, heldCount, heldCount)) },
                    leadingIcon = { Icon(Icons.Rounded.Inbox, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    shape = PillShape,
                    colors = AssistChipDefaults.assistChipColors(labelColor = onContainer, leadingIconContentColor = onContainer),
                )
            }
        }
    }
}

@Composable
private fun BellOrb(muting: Boolean) {
    val transition = rememberInfiniteTransition(label = "orb")
    val breath by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )
    val ripple by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing)),
        label = "ripple",
    )
    val settle by animateFloatAsState(
        targetValue = if (muting) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "settle",
    )
    val primary = MaterialTheme.colorScheme.primary
    val orbColor = if (muting) primary else MaterialTheme.colorScheme.secondaryContainer
    val iconColor = if (muting) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer

    Box(modifier = Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        // Two staggered ripples fading outward while muting.
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (settle > 0.01f) {
                val base = size.minDimension / 2 * 0.62f
                listOf(ripple, (ripple + 0.5f) % 1f).forEach { phase ->
                    drawCircle(
                        color = primary.copy(alpha = (1f - phase) * 0.35f * settle),
                        radius = base + (size.minDimension / 2 - base) * phase,
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .size(84.dp)
                .scale(if (muting) breath else 1f)
                .background(orbColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = muting,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn()) togetherWith
                        (scaleOut() + fadeOut())
                },
                label = "bell",
            ) { isMuting ->
                Icon(
                    imageVector = if (isMuting) Icons.Rounded.NotificationsPaused else Icons.Rounded.Notifications,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
    }
}
