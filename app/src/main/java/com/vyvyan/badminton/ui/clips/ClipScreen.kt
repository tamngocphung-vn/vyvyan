package com.vyvyan.badminton.ui.clips

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import java.time.LocalDate

@Composable
fun ClipRoute(
    onBack: () -> Unit,
    onCompare: (firstClipId: Long, secondClipId: Long) -> Unit,
    viewModel: ClipViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.isGone) { if (uiState.isGone) onBack() }
    val clip = uiState.clip ?: return

    val player = rememberClipPlayer(clip.filePath)
    val position by rememberPlayerPosition(player)
    val playWhenReady by rememberPlayWhenReady(player)
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    val isPlaying = playWhenReady && player.playbackState != Player.STATE_ENDED

    ClipScreen(
        uiState = uiState,
        positionMs = position,
        isPlaying = isPlaying,
        speed = speed,
        actions = ClipActions(
            onBack = onBack,
            onSeek = { player.seekTo(it); player.pause() },
            onPlayPause = {
                when {
                    isPlaying -> player.pause()
                    player.playbackState == Player.STATE_ENDED -> { player.seekTo(0); player.play() }
                    else -> player.play()
                }
            },
            onStep = { frames -> player.pause(); player.seekTo((player.currentPosition + frames * player.frameMs()).coerceIn(0, clip.durationMs)) },
            onSpeedChange = { speed = it; player.setPlaybackSpeed(it) },
            onMarkHit = { viewModel.markHit(player.currentPosition) },
            onSetShot = viewModel::setShot,
            onDelete = viewModel::delete,
            onCompare = { onCompare(clip.id, it) },
        ),
        video = { ClipVideo(player, it) },
    )
}

/** Grouped so the screen signature stays readable. */
data class ClipActions(
    val onBack: () -> Unit = {},
    val onSeek: (Long) -> Unit = {},
    val onPlayPause: () -> Unit = {},
    /** Moves by this many frames: negative steps back. */
    val onStep: (Int) -> Unit = {},
    val onSpeedChange: (Float) -> Unit = {},
    val onMarkHit: () -> Unit = {},
    val onSetShot: (ClipShot) -> Unit = {},
    val onDelete: () -> Unit = {},
    val onCompare: (otherClipId: Long) -> Unit = {},
)

/** [video] is a slot because previews have no player. */
@Composable
fun ClipScreen(
    uiState: ClipUiState,
    positionMs: Long,
    isPlaying: Boolean,
    speed: Float,
    actions: ClipActions,
    modifier: Modifier = Modifier,
    video: @Composable (Modifier) -> Unit,
) {
    val clip = uiState.clip ?: return
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    var choosingCompare by rememberSaveable { mutableStateOf(false) }

    Column(modifier.fillMaxSize().navigationBarsPadding()) {
        VyvyanTopBar(
            title = stringResource(clip.shot.labelRes),
            overline = clipDateText(clip.recordedOn),
            navigationIcon = {
                IconButton(onClick = actions.onBack) {
                    Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.action_back))
                }
            },
            actions = {
                IconButton(onClick = { confirmingDelete = true }) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.clip_delete))
                }
            },
        )
        video(Modifier.weight(1f).fillMaxWidth())
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Slider(
                value = positionMs.toFloat().coerceIn(0f, clip.durationMs.toFloat()),
                onValueChange = { actions.onSeek(it.toLong()) },
                valueRange = 0f..clip.durationMs.toFloat(),
            )
            Text(
                text = stringResource(R.string.clip_position, secondsText(positionMs), secondsText(clip.durationMs)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PlaybackControls(
                isPlaying = isPlaying,
                speed = speed,
                onStepBack = { actions.onStep(-1) },
                onPlayPause = actions.onPlayPause,
                onStepForward = { actions.onStep(1) },
                onSpeedChange = actions.onSpeedChange,
            )
            HitRow(clip, actions)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClipShot.entries.forEach { shot ->
                    FilterChip(
                        selected = clip.shot == shot,
                        onClick = { actions.onSetShot(shot) },
                        label = { Text(stringResource(shot.labelRes)) },
                    )
                }
            }
            OutlinedButton(
                onClick = { choosingCompare = true },
                enabled = clip.hitMs != null,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.clip_compare)) }
            if (clip.hitMs == null) {
                Text(
                    text = stringResource(R.string.clip_compare_needs_hit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.clip_delete_title)) },
            text = { Text(stringResource(R.string.clip_delete_body)) },
            confirmButton = {
                TextButton(onClick = { confirmingDelete = false; actions.onDelete() }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    if (choosingCompare) {
        CompareSheet(uiState.otherClips, onChoose = { choosingCompare = false; actions.onCompare(it) }, onDismiss = { choosingCompare = false })
    }
}

@Composable
private fun HitRow(clip: Clip, actions: ClipActions) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = actions.onMarkHit) {
            Text(stringResource(if (clip.hitMs == null) R.string.clip_mark_hit else R.string.clip_move_hit))
        }
        clip.hitMs?.let { hit ->
            TextButton(onClick = { actions.onSeek(hit) }) {
                Text(stringResource(R.string.clip_go_to_hit, secondsText(hit)))
            }
        }
    }
}

/** Clips without a marked hit are shown but can't be chosen, since there's nothing to line them up on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompareSheet(others: List<Clip>, onChoose: (Long) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = stringResource(R.string.clip_compare_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp).semantics { heading() },
        )
        if (others.isEmpty()) {
            Text(
                text = stringResource(R.string.clip_compare_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 32.dp),
            )
        }
        LazyColumn(Modifier.padding(top = 8.dp, bottom = 24.dp)) {
            items(others, key = { "clip-${it.id}" }) { other ->
                val enabled = other.hitMs != null
                val title = stringResource(other.shot.labelRes)
                val date = clipDateText(other.recordedOn)
                ListItem(
                    headlineContent = { Text(title) },
                    supportingContent = { Text(if (enabled) date else stringResource(R.string.clip_hit_missing, date)) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .heightIn(min = 56.dp)
                        .then(
                            if (enabled) {
                                Modifier.clickable { onChoose(other.id) }
                            } else {
                                Modifier.alpha(0.5f)
                            },
                        ),
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun ClipScreenPreview() {
    val clip = Clip(1, 1, ClipShot.Smash, LocalDate.of(2026, 11, 7), 12_000, 2_000_000, 6_200, "")
    VyvyanTheme {
        Surface {
            ClipScreen(
                uiState = ClipUiState(isLoading = false, clip = clip),
                positionMs = 6_200,
                isPlaying = false,
                speed = 0.5f,
                actions = ClipActions(),
                video = { Surface(it, color = MaterialTheme.colorScheme.surfaceContainerHighest) {} },
            )
        }
    }
}
