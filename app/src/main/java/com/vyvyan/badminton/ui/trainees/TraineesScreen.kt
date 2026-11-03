package com.vyvyan.badminton.ui.trainees

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.vyvyan.badminton.R
import com.vyvyan.badminton.ui.components.EmptyState
import com.vyvyan.badminton.ui.components.StickerAvatar
import com.vyvyan.badminton.ui.components.Stickers
import com.vyvyan.badminton.ui.components.TrainerAvatar
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.theme.VyvyanTheme

// A few stickers to hint at the avatar choice before any trainee exists.
private val previewStickerKeys = listOf("eevee", "raichu", "sprigatito", "snorlax", "mimikyu")

@Composable
fun TraineesScreen(modifier: Modifier = Modifier) {
    Column(modifier) {
        VyvyanTopBar(
            title = stringResource(R.string.nav_trainees),
            actions = { TrainerAvatar(Modifier.padding(end = 12.dp)) },
        )
        EmptyState(
            title = stringResource(R.string.trainees_empty_title),
            body = stringResource(R.string.trainees_empty_body),
            extra = {
                // Overlapping row of stickers; purely decorative.
                Row(horizontalArrangement = Arrangement.spacedBy((-12).dp)) {
                    previewStickerKeys.forEach {
                        StickerAvatar(Stickers.fromKey(it), size = 56.dp, decorative = true)
                    }
                }
            },
        )
    }
}

@PreviewLightDark
@Composable
private fun TraineesScreenPreview() {
    VyvyanTheme { Surface { TraineesScreen() } }
}
