package com.vyvyan.badminton.ui.calendar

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
fun CalendarScreen(modifier: Modifier = Modifier) {
    Column(modifier) {
        VyvyanTopBar(
            title = stringResource(R.string.nav_calendar),
            overline = stringResource(R.string.trainer_greeting),
            actions = { TrainerAvatar(Modifier.padding(end = 12.dp)) },
        )
        EmptyState(
            title = stringResource(R.string.calendar_empty_title),
            body = stringResource(R.string.calendar_empty_body),
        )
    }
}

@PreviewLightDark
@Composable
private fun CalendarScreenPreview() {
    VyvyanTheme { Surface { CalendarScreen() } }
}
