package com.vyvyan.badminton.ui.drills

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.DrillFormat
import com.vyvyan.badminton.domain.model.Level
import com.vyvyan.badminton.ui.components.EmptyState
import com.vyvyan.badminton.ui.components.TrainerAvatar
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import com.vyvyan.badminton.ui.trainees.labelRes

@Composable
fun DrillsRoute(
    onAddDrill: () -> Unit,
    onOpenDrill: (Long) -> Unit,
    viewModel: DrillsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DrillsScreen(uiState = uiState, onAddDrill = onAddDrill, onOpenDrill = onOpenDrill)
}

@Composable
fun DrillsScreen(
    uiState: DrillsUiState,
    onAddDrill: () -> Unit,
    onOpenDrill: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasDrills = uiState is DrillsUiState.Ready && uiState.groups.isNotEmpty()
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            VyvyanTopBar(
                title = stringResource(R.string.nav_drills),
                actions = { TrainerAvatar(Modifier.padding(end = 12.dp)) },
            )
        },
        floatingActionButton = {
            if (hasDrills) {
                val label = stringResource(R.string.drills_add)
                ExtendedFloatingActionButton(
                    onClick = onAddDrill,
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                    text = { Text(label) },
                    // This Material 3 version doesn't expose the FAB's text to accessibility services.
                    modifier = Modifier.semantics { contentDescription = label },
                )
            }
        },
    ) { innerPadding ->
        when (uiState) {
            // Local database reads are near-instant, so there's nothing to show while loading.
            DrillsUiState.Loading -> Unit
            is DrillsUiState.Ready ->
                if (uiState.groups.isEmpty()) {
                    EmptyState(
                        title = stringResource(R.string.drills_empty_title),
                        body = stringResource(R.string.drills_empty_body),
                        modifier = Modifier.padding(innerPadding),
                        extra = {
                            Button(onClick = onAddDrill) { Text(stringResource(R.string.drills_empty_action)) }
                        },
                    )
                } else {
                    DrillList(uiState.groups, onOpenDrill, Modifier.padding(innerPadding))
                }
        }
    }
}

@Composable
private fun DrillList(groups: List<DrillGroup>, onOpenDrill: (Long) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        // Room below the last row so the FAB never covers it.
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        groups.forEach { group ->
            item(key = "header-${group.level}") {
                Text(
                    text = stringResource(group.level?.labelRes ?: R.string.drills_no_level),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp)
                        .semantics { heading() },
                )
            }
            items(group.drills, key = { it.id }) { drill ->
                DrillRow(drill, onClick = { onOpenDrill(drill.id) })
                HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun DrillRow(drill: Drill, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = { Text(drill.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Column {
                // The section already names the level.
                Text(
                    text = drillTagLabels(drill, includeLevel = false).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                drill.description?.let { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
        },
        trailingContent = drillDosage(drill.defaultDurationMin, drill.defaultReps)?.let {
            { Text(it, style = MaterialTheme.typography.labelMedium) }
        },
    )
}

/** "10 min · 20 reps", "10 min", "20 reps", or null when neither is set. */
@Composable
fun drillDosage(minutes: Int?, reps: Int?): String? {
    val parts = listOfNotNull(
        minutes?.let { stringResource(R.string.drill_minutes, it) },
        reps?.let { pluralStringResource(R.plurals.drill_reps, it, it) },
    )
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

private val previewDrills = listOf(
    Drill(1, "Clear", DrillCategory.Clear, 10, null, "High, deep shots that push the opponent to the back line."),
    Drill(2, "Smash", DrillCategory.Smash, 10, 20, "Steep, powerful attacking shots from above the head."),
    Drill(3, "Jump smash", DrillCategory.Smash, null, 15, null, setOf(DrillCategory.Footwork), Level.Intermediate, setOf(DrillFormat.Solo)),
    Drill(4, "Net kill", DrillCategory.Net, 10, null, "Quick, sharp shots that push a loose net reply down."),
)

@PreviewLightDark
@Composable
private fun DrillsScreenPreview() {
    VyvyanTheme {
        DrillsScreen(DrillsUiState.Ready(groupByLevel(previewDrills)), onAddDrill = {}, onOpenDrill = {})
    }
}

@PreviewLightDark
@Composable
private fun DrillsScreenEmptyPreview() {
    VyvyanTheme { DrillsScreen(DrillsUiState.Ready(emptyList()), onAddDrill = {}, onOpenDrill = {}) }
}
