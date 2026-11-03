package com.vyvyan.badminton.ui.drills

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.vyvyan.badminton.R
import com.vyvyan.badminton.ui.components.EmptyState
import com.vyvyan.badminton.ui.components.TrainerAvatar
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.theme.VyvyanTheme

@Composable
fun DrillsScreen(modifier: Modifier = Modifier) {
    Column(modifier) {
        VyvyanTopBar(
            title = stringResource(R.string.nav_drills),
            actions = { TrainerAvatar(Modifier.padding(end = 12.dp)) },
        )
        EmptyState(
            title = stringResource(R.string.drills_empty_title),
            body = stringResource(R.string.drills_empty_body),
        )
    }
}

@PreviewLightDark
@Composable
private fun DrillsScreenPreview() {
    VyvyanTheme { Surface { DrillsScreen() } }
}
