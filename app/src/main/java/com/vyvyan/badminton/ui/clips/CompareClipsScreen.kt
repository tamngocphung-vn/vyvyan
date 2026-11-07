package com.vyvyan.badminton.ui.clips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.media3.exoplayer.ExoPlayer
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.ClipAlignment
import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import java.time.LocalDate
import kotlin.math.abs

/** The clips can drift apart while playing. A larger gap than this is corrected. */
private const val MAX_DRIFT_MS = 60L

@Composable
fun CompareClipsRoute(onBack: () -> Unit, viewModel: CompareClipsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.isGone) { if (uiState.isGone) onBack() }
    val older = uiState.older ?: return
    val newer = uiState.newer ?: return
    val alignment = uiState.alignment ?: return
    val olderHit = older.hitMs ?: return
    val newerHit = newer.hitMs ?: return

    val olderPlayer = rememberClipPlayer(older.filePath)
    val newerPlayer = rememberClipPlayer(newer.filePath)
    val olderPosition by rememberPlayerPosition(olderPlayer)
    var speed by rememberSaveable { mutableFloatStateOf(0.5f) }
    var isPlaying by remember { mutableStateOf(false) }
    var heldOffset by remember { mutableLongStateOf(0L) }

    fun pauseBoth() {
        isPlaying = false
        olderPlayer.pause()
        newerPlayer.pause()
    }
    fun seekBoth(offset: Long) {
        pauseBoth()
        heldOffset = offset.coerceIn(-alignment.beforeHitMs, alignment.afterHitMs)
        olderPlayer.seekTo(alignment.positionIn(olderHit, heldOffset))
        newerPlayer.seekTo(alignment.positionIn(newerHit, heldOffset))
    }

    // Opens on the hit, and stays there until the coach moves.
    LaunchedEffect(olderPlayer, newerPlayer) { seekBoth(0) }
    LaunchedEffect(speed) {
        olderPlayer.setPlaybackSpeed(speed)
        newerPlayer.setPlaybackSpeed(speed)
    }

    val offset = if (isPlaying) olderPosition - olderHit else heldOffset
    LaunchedEffect(isPlaying, olderPosition) {
        if (!isPlaying) return@LaunchedEffect
        if (offset >= alignment.afterHitMs) {
            seekBoth(alignment.afterHitMs)
        } else {
            val expected = alignment.positionIn(newerHit, offset)
            if (abs(newerPlayer.currentPosition - expected) > MAX_DRIFT_MS) newerPlayer.seekTo(expected)
        }
    }

    CompareClipsScreen(
        older = older,
        newer = newer,
        alignment = alignment,
        offsetMs = offset,
        isPlaying = isPlaying,
        speed = speed,
        onBack = onBack,
        onSeek = ::seekBoth,
        onPlayPause = {
            if (isPlaying) {
                seekBoth(offset)
            } else {
                // From the end, or at the hit, there's little left to see: start from the beginning.
                if (offset >= alignment.afterHitMs) seekBoth(-alignment.beforeHitMs)
                isPlaying = true
                olderPlayer.play()
                newerPlayer.play()
            }
        },
        onStep = { frames -> seekBoth(offset + frames * stepMs(olderPlayer, newerPlayer)) },
        onSpeedChange = { speed = it },
        olderVideo = { ClipVideo(olderPlayer, it) },
        newerVideo = { ClipVideo(newerPlayer, it) },
    )
}

/** Steps by the shorter frame, so neither clip skips a frame. */
private fun stepMs(first: ExoPlayer, second: ExoPlayer): Long = minOf(first.frameMs(), second.frameMs())

/** The older clip is on top. The videos are slots because previews have no player. */
@Composable
fun CompareClipsScreen(
    older: Clip,
    newer: Clip,
    alignment: ClipAlignment,
    offsetMs: Long,
    isPlaying: Boolean,
    speed: Float,
    onBack: () -> Unit,
    onSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onStep: (Int) -> Unit,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    olderVideo: @Composable (Modifier) -> Unit,
    newerVideo: @Composable (Modifier) -> Unit,
) {
    Column(modifier.fillMaxSize().navigationBarsPadding()) {
        VyvyanTopBar(
            title = stringResource(R.string.clip_compare_screen_title),
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.action_back))
                }
            },
        )
        ClipCaption(older)
        olderVideo(Modifier.weight(1f).fillMaxWidth())
        ClipCaption(newer)
        newerVideo(Modifier.weight(1f).fillMaxWidth())
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Slider(
                value = offsetMs.toFloat().coerceIn(-alignment.beforeHitMs.toFloat(), alignment.afterHitMs.toFloat()),
                onValueChange = { onSeek(it.toLong()) },
                valueRange = -alignment.beforeHitMs.toFloat()..alignment.afterHitMs.toFloat(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = offsetText(offsetMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onSeek(0) }) { Text(stringResource(R.string.clip_compare_at_hit)) }
            }
            PlaybackControls(
                isPlaying = isPlaying,
                speed = speed,
                onStepBack = { onStep(-1) },
                onPlayPause = onPlayPause,
                onStepForward = { onStep(1) },
                onSpeedChange = onSpeedChange,
            )
        }
    }
}

@Composable
private fun ClipCaption(clip: Clip) {
    Text(
        text = stringResource(R.string.clip_compare_caption, stringResource(clip.shot.labelRes), clipDateText(clip.recordedOn)),
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

/** "At the hit", or how far before or after it. */
@Composable
private fun offsetText(offsetMs: Long): String = when {
    abs(offsetMs) < 17 -> stringResource(R.string.clip_offset_at_hit)
    offsetMs < 0 -> stringResource(R.string.clip_offset_before, secondsText(-offsetMs))
    else -> stringResource(R.string.clip_offset_after, secondsText(offsetMs))
}

@PreviewLightDark
@Composable
private fun CompareClipsScreenPreview() {
    val older = Clip(1, 1, ClipShot.Smash, LocalDate.of(2026, 10, 1), 12_000, 2_000_000, 6_200, "")
    val newer = Clip(2, 1, ClipShot.Smash, LocalDate.of(2026, 11, 7), 14_000, 2_000_000, 5_950, "")
    VyvyanTheme {
        Surface {
            CompareClipsScreen(
                older = older,
                newer = newer,
                alignment = ClipAlignment(5_950, 5_800),
                offsetMs = -300,
                isPlaying = false,
                speed = 0.5f,
                onBack = {},
                onSeek = {},
                onPlayPause = {},
                onStep = {},
                onSpeedChange = {},
                olderVideo = { Surface(it, color = MaterialTheme.colorScheme.surfaceContainerHighest) {} },
                newerVideo = { Surface(it, color = MaterialTheme.colorScheme.surfaceContainerHigh) {} },
            )
        }
    }
}
