package com.vyvyan.badminton.ui.tactics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
import com.vyvyan.badminton.domain.Formation
import com.vyvyan.badminton.domain.continued
import com.vyvyan.badminton.domain.model.TacticMode
import com.vyvyan.badminton.domain.model.TacticPlay
import com.vyvyan.badminton.ui.components.EmptyState
import com.vyvyan.badminton.ui.components.TrainerAvatar
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import java.time.Instant

@Composable
fun TacticsRoute(onOpenPlay: (playId: Long) -> Unit, viewModel: TacticsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    TacticsScreen(uiState, onNewPlay = { onOpenPlay(0) }, onOpenPlay = onOpenPlay)
}

/** The coach's saved plays, newest first, each with a small picture of its first frame. */
@Composable
fun TacticsScreen(uiState: TacticsUiState, onNewPlay: () -> Unit, onOpenPlay: (Long) -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            VyvyanTopBar(
                title = stringResource(R.string.nav_tactics),
                actions = { TrainerAvatar(Modifier.padding(end = 12.dp)) },
            )
        },
        floatingActionButton = {
            val label = stringResource(R.string.tactics_new_play)
            ExtendedFloatingActionButton(
                onClick = onNewPlay,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(label) },
                modifier = Modifier.semantics { contentDescription = label },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) return@Scaffold
        if (uiState.plays.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.tactics_empty_title),
                body = stringResource(R.string.tactics_empty_body),
                modifier = Modifier.padding(innerPadding).fillMaxSize(),
            )
            return@Scaffold
        }
        LazyColumn(Modifier.padding(innerPadding).fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)) {
            items(uiState.plays, key = { "play-${it.id}" }) { play -> PlayRow(play) { onOpenPlay(play.id) } }
        }
    }
}

@Composable
private fun PlayRow(play: TacticPlay, onClick: () -> Unit) {
    val details = listOf(
        stringResource(play.mode.labelRes),
        pluralStringResource(R.plurals.tactics_frames, play.frames.size, play.frames.size),
    ).joinToString(" · ")
    ListItem(
        leadingContent = {
            // A picture only; the row's text says what it is.
            play.frames.firstOrNull()?.let { CourtBoard(it, play.mode, Modifier.size(width = 44.dp, height = 88.dp).clearDescription()) }
        },
        headlineContent = { Text(play.name) },
        supportingContent = { Text(details) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@PreviewLightDark
@Composable
private fun TacticsScreenPreview() {
    val first = Formation.DoublesAttack.frame().copy(arrows = sampleArrows())
    val plays = listOf(
        TacticPlay(1, "Clear → attack", TacticMode.Doubles, listOf(first, first.continued()), Instant.EPOCH),
        TacticPlay(2, "Singles base", TacticMode.Singles, listOf(Formation.SinglesBase.frame()), Instant.EPOCH),
    )
    VyvyanTheme { TacticsScreen(TacticsUiState(isLoading = false, plays = plays), onNewPlay = {}, onOpenPlay = {}) }
}
