package com.vyvyan.badminton.ui.technique

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.ui.clips.clipDateText
import com.vyvyan.badminton.ui.clips.labelRes
import com.vyvyan.badminton.ui.clips.secondsText
import com.vyvyan.badminton.ui.components.EmptyState
import com.vyvyan.badminton.ui.components.StickerAvatar
import com.vyvyan.badminton.ui.components.Stickers
import com.vyvyan.badminton.ui.components.TrainerAvatar
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import java.time.Instant
import java.time.LocalDate

@Composable
fun TechniqueRoute(onOpenClip: (clipId: Long) -> Unit, viewModel: TechniqueViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // The system picker needs no storage permission, and shows only what the coach chooses.
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.clipPicked(it.toString()) }
    }
    TechniqueScreen(
        uiState = uiState,
        actions = TechniqueActions(
            onPickClip = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
            onAddClip = viewModel::addClip,
            onCancelAdd = viewModel::cancelAdd,
            onFilterTrainee = viewModel::filterByTrainee,
            onFilterShot = viewModel::filterByShot,
            onOpenClip = onOpenClip,
        ),
    )
}

/** Grouped so the screen signature stays readable. */
data class TechniqueActions(
    val onPickClip: () -> Unit = {},
    val onAddClip: (traineeId: Long, ClipShot, LocalDate) -> Unit = { _, _, _ -> },
    val onCancelAdd: () -> Unit = {},
    /** Null shows everyone. */
    val onFilterTrainee: (Long?) -> Unit = {},
    val onFilterShot: (ClipShot?) -> Unit = {},
    val onOpenClip: (clipId: Long) -> Unit = {},
)

@Composable
fun TechniqueScreen(uiState: TechniqueUiState, actions: TechniqueActions, modifier: Modifier = Modifier) {
    val canAdd = uiState.trainees.isNotEmpty() && !uiState.isAdding
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            VyvyanTopBar(
                title = stringResource(R.string.nav_technique),
                actions = { TrainerAvatar(Modifier.padding(end = 12.dp)) },
            )
        },
        floatingActionButton = {
            if (canAdd) {
                val label = stringResource(R.string.clips_add)
                ExtendedFloatingActionButton(
                    onClick = actions.onPickClip,
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                    text = { Text(label) },
                    modifier = Modifier.semantics { contentDescription = label },
                )
            }
        },
    ) { innerPadding ->
        if (uiState.isLoading) return@Scaffold
        Column(Modifier.padding(innerPadding).fillMaxSize()) {
            if (uiState.clipCount == 0) {
                StatusLines(uiState)
                EmptyState(
                    title = stringResource(R.string.technique_empty_title),
                    body = stringResource(if (uiState.trainees.isEmpty()) R.string.clips_no_trainees else R.string.technique_empty_body),
                    modifier = Modifier.weight(1f),
                )
                return@Column
            }
            Filters(uiState, actions)
            StatusLines(uiState)
            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp), modifier = Modifier.weight(1f)) {
                if (uiState.clips.isEmpty()) {
                    item(key = "no-match") {
                        Text(
                            text = stringResource(R.string.technique_no_match),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                items(uiState.clips, key = { "clip-${it.clip.id}" }) { item -> ClipRow(item) { actions.onOpenClip(item.clip.id) } }
            }
        }
    }

    if (uiState.clipToAdd != null) {
        AddClipSheet(
            today = uiState.today,
            trainees = uiState.trainees,
            preselectedTraineeId = uiState.traineeFilter,
            onAdd = actions.onAddClip,
            onDismiss = actions.onCancelAdd,
        )
    }
}

/** Two scrolling rows of chips: who, then which shot. */
@Composable
private fun Filters(uiState: TechniqueUiState, actions: TechniqueActions) {
    val chipPadding = PaddingValues(horizontal = 16.dp)
    LazyRow(contentPadding = chipPadding, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        item(key = "all-trainees") {
            FilterChip(
                selected = uiState.traineeFilter == null,
                onClick = { actions.onFilterTrainee(null) },
                label = { Text(stringResource(R.string.technique_all_trainees)) },
            )
        }
        items(uiState.trainees, key = { "trainee-${it.id}" }) { trainee ->
            FilterChip(
                selected = uiState.traineeFilter == trainee.id,
                onClick = { actions.onFilterTrainee(trainee.id) },
                label = { Text(trainee.name) },
                leadingIcon = { StickerAvatar(Stickers.fromKey(trainee.avatarKey), size = 24.dp, decorative = true) },
            )
        }
    }
    LazyRow(contentPadding = chipPadding, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "all-shots") {
            FilterChip(
                selected = uiState.shotFilter == null,
                onClick = { actions.onFilterShot(null) },
                label = { Text(stringResource(R.string.technique_all_shots)) },
            )
        }
        items(ClipShot.entries, key = { "shot-${it.name}" }) { shot ->
            FilterChip(
                selected = uiState.shotFilter == shot,
                onClick = { actions.onFilterShot(shot) },
                label = { Text(stringResource(shot.labelRes)) },
            )
        }
    }
}

/** How much the clips take, and progress or failure of an add. */
@Composable
private fun StatusLines(uiState: TechniqueUiState) {
    val context = LocalContext.current
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        if (uiState.clipCount > 0) {
            Text(
                text = pluralStringResource(
                    R.plurals.clips_summary,
                    uiState.clipCount,
                    uiState.clipCount,
                    Formatter.formatShortFileSize(context, uiState.totalBytes),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (uiState.isAdding) {
            Text(stringResource(R.string.clips_adding), style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        if (uiState.addFailed) {
            Text(
                text = stringResource(R.string.clips_add_failed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun ClipRow(item: TechniqueClip, onClick: () -> Unit) {
    val clip = item.clip
    val details = listOfNotNull(
        clipDateText(clip.recordedOn),
        secondsText(clip.durationMs),
        if (clip.hitMs == null) stringResource(R.string.clips_hit_not_marked) else null,
    ).joinToString(" · ")
    ListItem(
        leadingContent = { ClipThumbnail(clip) },
        headlineContent = { Text(stringResource(R.string.technique_clip_title, item.trainee.name, stringResource(clip.shot.labelRes))) },
        supportingContent = { Text(details) },
        trailingContent = { StickerAvatar(Stickers.fromKey(item.trainee.avatarKey), size = 32.dp, decorative = true) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@PreviewLightDark
@Composable
private fun TechniqueScreenPreview() {
    val today = LocalDate.of(2026, 11, 7)
    val vivian = Trainee(1, "Vivian", avatarKey = "eevee", createdAt = Instant.EPOCH)
    val an = Trainee(2, "An", avatarKey = "raichu", createdAt = Instant.EPOCH)
    val clips = listOf(
        TechniqueClip(Clip(1, 1, ClipShot.Smash, today, 13_700, 2_200_000, 5_950, ""), vivian),
        TechniqueClip(Clip(2, 2, ClipShot.StickSmash, today.minusDays(3), 19_400, 3_100_000, null, ""), an),
    )
    VyvyanTheme {
        TechniqueScreen(
            uiState = TechniqueUiState(
                today = today,
                isLoading = false,
                clips = clips,
                clipCount = 2,
                totalBytes = 5_300_000,
                trainees = listOf(an, vivian),
            ),
            actions = TechniqueActions(),
        )
    }
}
