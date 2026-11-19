package com.vyvyan.badminton.ui.clips

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import com.vyvyan.badminton.domain.firstPassed
import com.vyvyan.badminton.domain.model.Sketch
import com.vyvyan.badminton.domain.near
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
fun ClipRoute(onBack: () -> Unit, viewModel: ClipViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.isGone) { if (uiState.isGone) onBack() }
    val clip = uiState.clip ?: return

    val player = rememberClipPlayer(clip.filePath)
    val position by rememberPlayerPosition(player)
    val playWhenReady by rememberPlayWhenReady(player)
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    val isPlaying = playWhenReady && player.playbackState != Player.STATE_ENDED
    var isDrawing by rememberSaveable { mutableStateOf(false) }
    var tool by rememberSaveable { mutableStateOf(SketchTool.Pen) }
    // Half a frame: a pause can land anywhere inside the frame that was drawn on.
    val toleranceMs = (player.frameMs() / 2).coerceAtLeast(1)

    // Playing stops on each drawn moment, so the coach can explain it.
    val drawings by rememberUpdatedState(uiState.drawings)
    LaunchedEffect(player, isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        val startedAt = player.currentPosition
        var last = startedAt
        while (true) {
            withFrameNanos {}
            val now = player.currentPosition
            val passed = if (now > last) drawings.firstPassed(maxOf(last, startedAt + toleranceMs), now) else null
            if (passed != null) {
                player.pause()
                player.seekTo(passed.positionMs)
                break
            }
            last = now
        }
    }

    ClipScreen(
        uiState = uiState,
        positionMs = position,
        isPlaying = isPlaying,
        speed = speed,
        toleranceMs = toleranceMs,
        isDrawing = isDrawing,
        tool = tool,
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
            onDrawingChange = { drawing -> isDrawing = drawing; if (drawing) player.pause() },
            onToolChange = { tool = it },
            onAddSketch = { viewModel.addSketch(player.currentPosition, toleranceMs, it) },
            onReplaceSketch = { index, sketch -> viewModel.replaceSketch(player.currentPosition, toleranceMs, index, sketch) },
            onUndoSketch = { viewModel.undoSketch(player.currentPosition, toleranceMs) },
            onClearDrawing = { viewModel.clearDrawing(player.currentPosition, toleranceMs) },
        ),
        video = { modifier, overlay -> ClipVideo(player, modifier, overlay) },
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
    /** Turns drawing on (pausing the video) or off. */
    val onDrawingChange: (Boolean) -> Unit = {},
    val onToolChange: (SketchTool) -> Unit = {},
    val onAddSketch: (Sketch) -> Unit = {},
    val onReplaceSketch: (Int, Sketch) -> Unit = { _, _ -> },
    val onUndoSketch: () -> Unit = {},
    val onClearDrawing: () -> Unit = {},
)

/**
 * [video] is a slot because previews have no player; it lays the overlay it's given over the picture. Marks drawn on
 * a frame show while the video is paused there (within [toleranceMs]).
 */
@Composable
fun ClipScreen(
    uiState: ClipUiState,
    positionMs: Long,
    isPlaying: Boolean,
    speed: Float,
    actions: ClipActions,
    modifier: Modifier = Modifier,
    toleranceMs: Long = 16,
    isDrawing: Boolean = false,
    tool: SketchTool = SketchTool.Pen,
    video: @Composable (Modifier, @Composable (Modifier, Float) -> Unit) -> Unit,
) {
    val clip = uiState.clip ?: return
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    var confirmingClear by rememberSaveable { mutableStateOf(false) }
    val drawing = if (isPlaying) null else uiState.drawings.near(positionMs, toleranceMs)
    val sketches = drawing?.sketches.orEmpty()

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
                if (isDrawing) {
                    TextButton(
                        onClick = { actions.onDrawingChange(false) },
                        colors = ButtonDefaults.textButtonColors(contentColor = VyvyanTheme.extraColors.headerAccent),
                    ) { Text(stringResource(R.string.clip_draw_done)) }
                } else {
                    IconButton(onClick = { actions.onDrawingChange(true) }) {
                        Icon(painterResource(R.drawable.ic_draw), contentDescription = stringResource(R.string.clip_draw))
                    }
                }
                IconButton(onClick = { confirmingDelete = true }) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.clip_delete))
                }
            },
        )
        video(Modifier.weight(1f).fillMaxWidth()) { overlayModifier, aspect ->
            if (sketches.isNotEmpty() || isDrawing) {
                ClipSketchLayer(
                    sketches = sketches,
                    tool = if (isDrawing && !isPlaying) tool else null,
                    aspect = aspect,
                    frameKey = drawing?.positionMs ?: positionMs,
                    onAdd = actions.onAddSketch,
                    onReplace = actions.onReplaceSketch,
                    modifier = overlayModifier,
                )
            }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Slider(
                value = positionMs.toFloat().coerceIn(0f, clip.durationMs.toFloat()),
                onValueChange = { actions.onSeek(it.toLong()) },
                valueRange = 0f..clip.durationMs.toFloat(),
            )
            DrawingMarks(uiState.drawings.map { it.positionMs }, clip.durationMs)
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
            if (isDrawing) {
                SketchTools(tool, hasMarks = sketches.isNotEmpty(), actions, onClear = { confirmingClear = true })
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClipShot.entries.forEach { shot ->
                        FilterChip(
                            selected = clip.shot == shot,
                            onClick = { actions.onSetShot(shot) },
                            label = { Text(stringResource(shot.labelRes)) },
                        )
                    }
                }
            }
        }
    }

    if (confirmingClear) {
        AlertDialog(
            onDismissRequest = { confirmingClear = false },
            title = { Text(stringResource(R.string.clip_clear_title)) },
            confirmButton = {
                TextButton(onClick = { confirmingClear = false; actions.onClearDrawing() }) { Text(stringResource(R.string.clip_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingClear = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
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

/** Pen, arrow, circle and angle, then undo and clear for the frame shown, with a hint for the tool. */
@Composable
private fun SketchTools(tool: SketchTool, hasMarks: Boolean, actions: ClipActions, onClear: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                SketchTool.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = option == tool,
                        onClick = { actions.onToolChange(option) },
                        shape = SegmentedButtonDefaults.itemShape(index, SketchTool.entries.size),
                        icon = {},
                        label = { Icon(painterResource(option.icon), contentDescription = stringResource(option.label)) },
                    )
                }
            }
            IconButton(onClick = actions.onUndoSketch, enabled = hasMarks) {
                Icon(painterResource(R.drawable.ic_undo), contentDescription = stringResource(R.string.clip_sketch_undo))
            }
            IconButton(onClick = onClear, enabled = hasMarks) {
                Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.clip_sketch_clear))
            }
        }
        Text(
            text = stringResource(tool.hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Small ticks under the scrubber where something is drawn. */
@Composable
private fun DrawingMarks(positions: List<Long>, durationMs: Long) {
    if (positions.isEmpty() || durationMs <= 0) return
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(6.dp).padding(horizontal = SliderTrackInset)) {
        positions.forEach { ms ->
            val x = size.width * (ms.toFloat() / durationMs).coerceIn(0f, 1f)
            drawCircle(color, radius = 3.dp.toPx(), center = Offset(x, size.height / 2))
        }
    }
}

/** Where the Material 3 slider puts value 0 and the end: half its 4dp thumb in from each edge (checked on the emulator). */
private val SliderTrackInset = 2.dp

@PreviewLightDark
@Composable
private fun ClipScreenPreview() {
    val clip = Clip(1, ClipShot.Smash, LocalDate.of(2026, 11, 7), 12_000, 2_000_000, 6_200, "")
    VyvyanTheme {
        Surface {
            ClipScreen(
                uiState = ClipUiState(isLoading = false, clip = clip),
                positionMs = 6_200,
                isPlaying = false,
                speed = 0.5f,
                actions = ClipActions(),
                video = { modifier, _ -> Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainerHighest) {} },
            )
        }
    }
}
