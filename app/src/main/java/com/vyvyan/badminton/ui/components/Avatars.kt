package com.vyvyan.badminton.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vyvyan.badminton.R
import com.vyvyan.badminton.ui.theme.VyvyanTheme

/**
 * A trainee's sticker in a white circle. The stickers have opaque white backgrounds, so the
 * white backing keeps them looking right in dark theme too.
 *
 * Pass [decorative] = true when nearby text already names the trainee, so screen readers
 * don't announce the sticker twice.
 */
@Composable
fun StickerAvatar(
    sticker: Sticker,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    decorative: Boolean = false,
) {
    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Image(
            painter = painterResource(sticker.imageRes),
            contentDescription = if (decorative) null else stringResource(sticker.nameRes),
            modifier = Modifier.padding(size * 0.06f),
        )
    }
}

/** The trainer is always Coach Dragonite. The image is transparent, so it needs no backing. */
@Composable
fun TrainerAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    decorative: Boolean = false,
) {
    Image(
        painter = painterResource(R.drawable.mascot_dragonite),
        contentDescription = if (decorative) null else stringResource(R.string.trainer_avatar_description),
        modifier = modifier.size(size),
    )
}

@PreviewLightDark
@Composable
private fun AvatarsPreview() {
    VyvyanTheme {
        Surface {
            Row(Modifier.padding(16.dp)) {
                TrainerAvatar(size = 56.dp)
                Stickers.all.take(4).forEach {
                    StickerAvatar(it, size = 56.dp, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}
