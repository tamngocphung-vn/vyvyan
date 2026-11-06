package com.vyvyan.badminton.ui.day

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vyvyan.badminton.R
import com.vyvyan.badminton.ui.components.badgeHowText
import com.vyvyan.badminton.ui.components.imageRes
import com.vyvyan.badminton.ui.components.nameRes

private const val BADGE_START_SCALE = 0.3f

/** The badge bounces in. Several badges earned at once come one after the other. */
@Composable
internal fun BadgeCelebrationDialog(celebration: BadgeCelebration, onDismiss: () -> Unit) {
    val scale = remember(celebration) { Animatable(BADGE_START_SCALE) }
    LaunchedEffect(celebration) {
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Image(
                painter = painterResource(celebration.badge.imageRes),
                contentDescription = null, // the name is right below
                modifier = Modifier.size(160.dp).scale(scale.value),
            )
        },
        title = {
            Text(
                text = stringResource(R.string.badge_celebration_title, celebration.traineeName),
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(celebration.badge.nameRes),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
                Text(badgeHowText(celebration.badge), textAlign = TextAlign.Center)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.badge_celebration_action)) }
        },
    )
}
