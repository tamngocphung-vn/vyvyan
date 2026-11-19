package com.vyvyan.badminton.ui.trainees

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.Level
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.ui.components.EmptyState
import com.vyvyan.badminton.ui.components.StickerAvatar
import com.vyvyan.badminton.ui.components.Stickers
import com.vyvyan.badminton.ui.components.TrainerAvatar
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import java.time.Instant

// A few stickers to hint at the avatar choice before any trainee exists.
private val previewStickerKeys = listOf("eevee", "raichu", "sprigatito", "snorlax", "mimikyu")

@Composable
fun TraineesRoute(
    onAddTrainee: () -> Unit,
    onOpenTrainee: (Long) -> Unit,
    viewModel: TraineesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val quickView by viewModel.quickView.collectAsStateWithLifecycle()
    TraineesScreen(uiState = uiState, onAddTrainee = onAddTrainee, onTapTrainee = viewModel::showQuickView)
    quickView?.let { view ->
        TraineeQuickViewSheet(
            view = view,
            onDetails = {
                viewModel.closeQuickView()
                onOpenTrainee(view.trainee.id)
            },
            onDismiss = viewModel::closeQuickView,
        )
    }
}

@Composable
fun TraineesScreen(
    uiState: TraineesUiState,
    onAddTrainee: () -> Unit,
    /** Opens the quick view; the trainee card is one more tap from there. */
    onTapTrainee: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasTrainees = uiState is TraineesUiState.Ready && uiState.items.isNotEmpty()
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            VyvyanTopBar(
                title = stringResource(R.string.nav_trainees),
                actions = { TrainerAvatar(Modifier.padding(end = 12.dp)) },
            )
        },
        floatingActionButton = {
            if (hasTrainees) {
                val label = stringResource(R.string.trainees_add)
                ExtendedFloatingActionButton(
                    onClick = onAddTrainee,
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                    text = { Text(label) },
                    // This Material 3 version doesn't expose the FAB's text to accessibility services.
                    modifier = Modifier.semantics { contentDescription = label },
                )
            }
        },
    ) { innerPadding ->
        when (uiState) {
            TraineesUiState.Loading -> Unit
            is TraineesUiState.Ready ->
                if (uiState.items.isEmpty()) {
                    EmptyState(
                        title = stringResource(R.string.trainees_empty_title),
                        body = stringResource(R.string.trainees_empty_body),
                        modifier = Modifier.padding(innerPadding),
                        extra = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                // Overlapping row of stickers; purely decorative.
                                Row(horizontalArrangement = Arrangement.spacedBy((-12).dp)) {
                                    previewStickerKeys.forEach {
                                        StickerAvatar(Stickers.fromKey(it), size = 56.dp, decorative = true)
                                    }
                                }
                                Spacer(Modifier.height(24.dp))
                                Button(onClick = onAddTrainee) { Text(stringResource(R.string.trainees_empty_action)) }
                            }
                        },
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.padding(innerPadding).fillMaxSize(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
                    ) {
                        items(uiState.items, key = { it.trainee.id }) { item ->
                            TraineeRow(item, onClick = { onTapTrainee(item.trainee.id) })
                            HorizontalDivider(Modifier.padding(start = 88.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
        }
    }
}

@Composable
private fun TraineeRow(item: TraineeListItem, onClick: () -> Unit) {
    val trainee = item.trainee
    val details = listOfNotNull(
        trainee.nickname?.let { "“$it”" },
        stringResource(trainee.level.labelRes),
        trainee.birthYear?.let { stringResource(R.string.trainee_born, it) },
    ).joinToString(" · ")

    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = { StickerAvatar(Stickers.fromKey(trainee.avatarKey), size = 56.dp, decorative = true) },
        headlineContent = {
            Text(trainee.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = { Text(details, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingContent = if (item.currentStreak > 0) {
            { StreakBadge(item.currentStreak) }
        } else {
            null
        },
    )
}

/** Gold flame plus the streak count. Read as a single phrase by screen readers. */
@Composable
fun StreakBadge(streak: Int, modifier: Modifier = Modifier) {
    val description = pluralStringResource(R.plurals.trainee_streak_description, streak, streak)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_streak),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = streak.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.tertiary,
        )
    }
}

private val previewItems = listOf(
    TraineeListItem(Trainee(1, "Vivian", "Vi", 2017, Level.Beginner, avatarKey = "eevee", createdAt = Instant.EPOCH), 4),
    TraineeListItem(Trainee(2, "An", null, null, Level.Intermediate, avatarKey = "raichu", createdAt = Instant.EPOCH), 0),
)

@PreviewLightDark
@Composable
private fun TraineesScreenPreview() {
    VyvyanTheme { TraineesScreen(TraineesUiState.Ready(previewItems), onAddTrainee = {}, onTapTrainee = {}) }
}

@PreviewLightDark
@Composable
private fun TraineesScreenEmptyPreview() {
    VyvyanTheme { TraineesScreen(TraineesUiState.Ready(emptyList()), onAddTrainee = {}, onTapTrainee = {}) }
}
