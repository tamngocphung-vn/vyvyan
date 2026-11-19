package com.vyvyan.badminton.ui.clips

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.modifiers.resizeWithContentScale
import androidx.media3.ui.compose.state.rememberPresentationState
import com.vyvyan.badminton.R
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import java.io.File
import kotlin.math.roundToLong

private const val FALLBACK_FRAME_MS = 33L

/**
 * The emulator's hardware decoder starts and then fails on the first data it's given (API 37, Media3 1.11), which the
 * decoder fallback doesn't catch. It exists only on emulators, so this changes nothing on a real phone.
 */
@OptIn(UnstableApi::class)
private fun emulatorDecoderLast(): MediaCodecSelector = MediaCodecSelector { mimeType, secure, tunneling ->
    MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, secure, tunneling).sortedBy { "goldfish" in it.name }
}

/** Playback speeds offered for watching technique. */
val ClipSpeeds = listOf(1f, 0.5f, 0.25f)

/**
 * Muted: at a court, the sound is mostly the neighbouring courts. Seeks land on the exact frame. If the phone's
 * main decoder fails, for example on an unusual trainee video, it falls back to another one.
 */
@OptIn(UnstableApi::class)
@Composable
fun rememberClipPlayer(path: String): ExoPlayer {
    val context = LocalContext.current
    val player = remember(path) {
        val renderers = DefaultRenderersFactory(context)
            .setMediaCodecSelector(emulatorDecoderLast())
            .setEnableDecoderFallback(true)
        ExoPlayer.Builder(context, renderers).build().apply {
            setSeekParameters(SeekParameters.EXACT)
            volume = 0f
            setMediaItem(MediaItem.fromUri(File(path).toUri()))
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.pause() }
    return player
}

/** The length of one frame of this video, for stepping. */
@OptIn(UnstableApi::class)
fun ExoPlayer.frameMs(): Long {
    val rate = videoFormat?.frameRate ?: return FALLBACK_FRAME_MS
    return if (rate > 0) (1000f / rate).roundToLong() else FALLBACK_FRAME_MS
}

/** The player's position, updated every screen frame. */
@Composable
fun rememberPlayerPosition(player: Player): State<Long> {
    val position = remember(player) { mutableLongStateOf(player.currentPosition.coerceAtLeast(0)) }
    LaunchedEffect(player) {
        while (true) {
            withFrameNanos {}
            position.longValue = player.currentPosition.coerceAtLeast(0)
        }
    }
    return position
}

/** Whether the player is playing or about to, so the button doesn't flicker while it buffers. */
@Composable
fun rememberPlayWhenReady(player: Player): State<Boolean> {
    val playing = remember(player) { mutableStateOf(player.playWhenReady) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                playing.value = playWhenReady
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    return playing
}

/** True once the player has given up on the video, so the screen can say so instead of staying blank. */
@Composable
private fun rememberPlayerFailed(player: Player): State<Boolean> {
    val failed = remember(player) { mutableStateOf(player.playerError != null) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                failed.value = true
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    return failed
}

/**
 * The video, fitted inside the space it's given. [overlay] is laid exactly over the picture once its size is known,
 * and gets the picture's width / height.
 */
@OptIn(UnstableApi::class)
@Composable
fun ClipVideo(player: Player, modifier: Modifier = Modifier, overlay: @Composable (Modifier, Float) -> Unit = { _, _ -> }) {
    val presentation = rememberPresentationState(player)
    val failed by rememberPlayerFailed(player)
    Box(modifier.background(VyvyanTheme.extraColors.header), contentAlignment = Alignment.Center) {
        PlayerSurface(
            player = player,
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            modifier = Modifier.resizeWithContentScale(ContentScale.Fit, presentation.videoSizeDp),
        )
        val videoSize = presentation.videoSizeDp
        if (videoSize != null && videoSize.isSpecified && videoSize.width > 0f && videoSize.height > 0f && !failed) {
            // The resize only caps the size, so the overlay fills what's left: exactly the picture.
            overlay(Modifier.resizeWithContentScale(ContentScale.Fit, videoSize).fillMaxSize(), videoSize.width / videoSize.height)
        }
        if (failed) {
            Text(
                text = stringResource(R.string.clip_cannot_play),
                color = VyvyanTheme.extraColors.onHeader,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp),
            )
        }
    }
}

/** Step back a frame, play or pause, step forward a frame, and the speed. */
@Composable
fun PlaybackControls(
    isPlaying: Boolean,
    speed: Float,
    onStepBack: () -> Unit,
    onPlayPause: () -> Unit,
    onStepForward: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        IconButton(onClick = onStepBack) {
            Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = stringResource(R.string.clip_step_back))
        }
        IconButton(onClick = onPlayPause) {
            Icon(
                painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                contentDescription = stringResource(if (isPlaying) R.string.clip_pause else R.string.clip_play),
            )
        }
        IconButton(onClick = onStepForward) {
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = stringResource(R.string.clip_step_forward))
        }
        ClipSpeeds.forEach { option ->
            FilterChip(
                selected = speed == option,
                onClick = { onSpeedChange(option) },
                label = {
                    Text(
                        stringResource(
                            when (option) {
                                1f -> R.string.clip_speed_full
                                0.5f -> R.string.clip_speed_half
                                else -> R.string.clip_speed_quarter
                            },
                        ),
                    )
                },
            )
        }
    }
}
