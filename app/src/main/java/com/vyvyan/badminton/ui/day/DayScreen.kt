package com.vyvyan.badminton.ui.day

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.Attendance
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.PlannedDrill
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.ui.components.StickerAvatar
import com.vyvyan.badminton.ui.components.Stickers
import com.vyvyan.badminton.ui.components.TrainerAvatar
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.components.weekdayDateText
import com.vyvyan.badminton.ui.drills.drillDosage
import com.vyvyan.badminton.ui.drills.categoryLabelUnlessSameAs
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import java.time.Instant
import java.time.LocalDate

@Composable
fun DayRoute(onBack: () -> Unit, viewModel: DayViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DayScreen(
        uiState = uiState,
        actions = DayActions(
            onBack = onBack,
            onAddDrill = viewModel::addDrill,
            onUpdateDrill = viewModel::updateDrill,
            onRemoveDrill = viewModel::removeDrill,
            onMoveDrill = viewModel::moveDrill,
            onReorderDrills = viewModel::reorderDrills,
            onSetAssigned = viewModel::setAssigned,
            onSetAttendance = viewModel::setAttendance,
            onCelebrationShown = viewModel::celebrationShown,
        ),
    )
}

/** Grouped so the screen signature stays readable. */
data class DayActions(
    val onBack: () -> Unit = {},
    val onAddDrill: (Drill) -> Unit = {},
    val onUpdateDrill: (plannedDrillId: Long, minutes: Int?, reps: Int?, notes: String?) -> Unit = { _, _, _, _ -> },
    val onRemoveDrill: (plannedDrillId: Long) -> Unit = {},
    val onMoveDrill: (plannedDrillId: Long, up: Boolean) -> Unit = { _, _ -> },
    val onReorderDrills: (orderedIds: List<Long>) -> Unit = {},
    val onSetAssigned: (traineeId: Long, assigned: Boolean) -> Unit = { _, _ -> },
    val onSetAttendance: (traineeId: Long, attendance: Attendance) -> Unit = { _, _ -> },
    val onCelebrationShown: () -> Unit = {},
)

@Composable
fun DayScreen(uiState: DayUiState, actions: DayActions, modifier: Modifier = Modifier) {
    var addingDrill by rememberSaveable { mutableStateOf(false) }
    var assigning by rememberSaveable { mutableStateOf(false) }
    var editingDrillId by rememberSaveable { mutableStateOf<Long?>(null) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val drag = remember { DrillDragState(uiState.drills, listState, scope, actions.onReorderDrills) }
    LaunchedEffect(uiState.drills) { drag.sync(uiState.drills) }
    LaunchedEffect(drag.isDragging) {
        while (drag.isDragging) {
            withFrameNanos {}
            drag.autoScrollStep()
        }
    }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            VyvyanTopBar(
                title = weekdayDateText(uiState.date, showYear = !uiState.isThisYear),
                overline = if (uiState.isToday) stringResource(R.string.calendar_today) else null,
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = { TrainerAvatar(Modifier.padding(end = 12.dp)) },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) return@Scaffold
        LazyColumn(
            state = listState,
            modifier = Modifier.padding(innerPadding).fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "drills-header") {
                SectionHeader(stringResource(R.string.day_section_drills), stringResource(R.string.day_add_drill), R.drawable.ic_add) {
                    addingDrill = true
                }
            }
            if (uiState.drills.isEmpty()) item(key = "drills-empty") { Hint(stringResource(R.string.day_no_drills)) }
            // Keys are prefixed: drill and trainee ids can be equal, and duplicate keys crash a LazyColumn.
            itemsIndexed(drag.drills, key = { _, drill -> drillKey(drill.id) }) { index, drill ->
                PlannedDrillRow(
                    number = index + 1,
                    drill = drill,
                    drag = drag,
                    canMoveUp = index > 0,
                    canMoveDown = index < drag.drills.lastIndex,
                    onClick = { editingDrillId = drill.id },
                    onMove = { up -> actions.onMoveDrill(drill.id, up) },
                    modifier = if (drag.draggedId == drill.id) {
                        Modifier.zIndex(1f).graphicsLayer { translationY = drag.draggedOffset }
                    } else {
                        Modifier.animateItem()
                    },
                )
            }

            item(key = "trainees-header") {
                SectionHeader(stringResource(R.string.day_section_trainees), stringResource(R.string.day_assign), R.drawable.ic_person_add) {
                    assigning = true
                }
            }
            if (!uiState.canMarkAttendance && uiState.assigned.isNotEmpty()) {
                item(key = "future-hint") { Hint(stringResource(R.string.day_future_hint)) }
            }
            if (uiState.assigned.isEmpty()) item(key = "trainees-empty") { Hint(stringResource(R.string.day_no_trainees)) }
            items(uiState.assigned, key = { "trainee-${it.trainee.id}" }) { item ->
                AssignedTraineeRow(item, uiState.canMarkAttendance) { actions.onSetAttendance(item.trainee.id, it) }
            }
        }
    }

    uiState.celebration?.let { BadgeCelebrationDialog(it, actions.onCelebrationShown) }

    if (addingDrill) {
        AddDrillSheet(
            library = uiState.library,
            onAdd = {
                actions.onAddDrill(it)
                addingDrill = false
            },
            onDismiss = { addingDrill = false },
        )
    }
    if (assigning) {
        AssignSheet(uiState.allTrainees, uiState.assigned, actions.onSetAssigned, onDismiss = { assigning = false })
    }
    // If the drill disappears (removed elsewhere), simply don't show its sheet.
    editingDrillId?.let { id -> uiState.drills.firstOrNull { it.id == id } }?.let { drill ->
        EditPlannedDrillSheet(
            drill = drill,
            onSave = { minutes, reps, notes ->
                actions.onUpdateDrill(drill.id, minutes, reps, notes)
                editingDrillId = null
            },
            onRemove = {
                actions.onRemoveDrill(drill.id)
                editingDrillId = null
            },
            onDismiss = { editingDrillId = null },
        )
    }
}

@Composable
private fun SectionHeader(title: String, actionLabel: String, actionIcon: Int, onAction: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        TextButton(onClick = onAction) {
            Icon(painterResource(actionIcon), contentDescription = null, modifier = Modifier.size(18.dp))
            Text(actionLabel, Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** Drag the handle to reorder. Screen readers, which can't drag, get "move up/down" actions on the row instead. */
@Composable
private fun PlannedDrillRow(
    number: Int,
    drill: PlannedDrill,
    drag: DrillDragState,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onMove: (up: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val moveUp = stringResource(R.string.day_move_up, drill.drillName)
    val moveDown = stringResource(R.string.day_move_down, drill.drillName)
    val details = listOfNotNull(
        categoryLabelUnlessSameAs(drill.category, drill.drillName),
        drillDosage(drill.durationMin, drill.reps),
        drill.notes,
    ).joinToString(" · ")
    Column(modifier) {
        ListItem(
            modifier = Modifier
                .clickable(onClick = onClick)
                .semantics {
                    customActions = listOfNotNull(
                        CustomAccessibilityAction(moveUp) { onMove(true); true }.takeIf { canMoveUp },
                        CustomAccessibilityAction(moveDown) { onMove(false); true }.takeIf { canMoveDown },
                    )
                },
            leadingContent = {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(32.dp)) {
                    Text(
                        text = number.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.wrapContentSize(Alignment.Center),
                    )
                }
            },
            headlineContent = { Text(drill.drillName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            supportingContent = details.takeIf { it.isNotEmpty() }?.let { { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
            trailingContent = {
                Icon(
                    painter = painterResource(R.drawable.ic_drag_indicator),
                    contentDescription = stringResource(R.string.day_drag_handle, drill.drillName),
                    modifier = Modifier
                        .pointerInput(drill.id) {
                            detectDragGestures(
                                onDragStart = { drag.onDragStart(drill.id) },
                                onDragEnd = drag::onDragEnd,
                                onDragCancel = drag::onDragEnd,
                            ) { change, amount ->
                                change.consume()
                                drag.onDrag(amount.y)
                            }
                        }
                        .size(48.dp)
                        .wrapContentSize(Alignment.Center),
                )
            },
            shadowElevation = if (drag.draggedId == drill.id) 8.dp else 0.dp,
        )
        HorizontalDivider(Modifier.padding(start = 64.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Sticker, name, and Trained/Excused chips. Tapping the selected chip again sets it back to unmarked. */
@Composable
private fun AssignedTraineeRow(item: AssignedTrainee, canMark: Boolean, onSet: (Attendance) -> Unit) {
    ListItem(
        leadingContent = { StickerAvatar(Stickers.fromKey(item.trainee.avatarKey), size = 48.dp, decorative = true) },
        headlineContent = { Text(item.trainee.name, style = MaterialTheme.typography.titleMedium) },
        supportingContent = if (canMark) {
            {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AttendanceChip(Attendance.Trained, item.attendance, R.string.attendance_trained, onSet)
                    AttendanceChip(Attendance.Excused, item.attendance, R.string.attendance_excused, onSet)
                }
            }
        } else {
            null
        },
    )
}

@Composable
private fun AttendanceChip(value: Attendance, current: Attendance, labelRes: Int, onSet: (Attendance) -> Unit) {
    val selected = value == current
    FilterChip(
        selected = selected,
        onClick = { onSet(if (selected) Attendance.Unmarked else value) },
        label = { Text(stringResource(labelRes)) },
        leadingIcon = if (selected) {
            { Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
            null
        },
        colors = if (value == Attendance.Trained) {
            FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        } else {
            FilterChipDefaults.filterChipColors()
        },
    )
}

@PreviewLightDark
@Composable
private fun DayScreenPreview() {
    val today = LocalDate.of(2026, 11, 3)
    val drills = listOf(
        PlannedDrill(1, today, 1, "Drive", DrillCategory.Drive, 0, 10, null, null),
        PlannedDrill(2, today, 4, "Smash", DrillCategory.Smash, 1, 10, 20, "Jump smash finish"),
    )
    val vivian = Trainee(1, "Vivian", avatarKey = "eevee", createdAt = Instant.EPOCH)
    val an = Trainee(2, "An", avatarKey = "raichu", createdAt = Instant.EPOCH)
    VyvyanTheme {
        DayScreen(
            uiState = DayUiState(
                date = today,
                isToday = true,
                canMarkAttendance = true,
                isLoading = false,
                drills = drills,
                assigned = listOf(AssignedTrainee(an, Attendance.Excused), AssignedTrainee(vivian, Attendance.Trained)),
                allTrainees = listOf(an, vivian),
            ),
            actions = DayActions(),
        )
    }
}
