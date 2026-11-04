package com.vyvyan.badminton.ui.day

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.Attendance
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.PlannedDrill
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.ui.components.NumberField
import com.vyvyan.badminton.ui.components.StickerAvatar
import com.vyvyan.badminton.ui.components.Stickers
import com.vyvyan.badminton.ui.drills.drillDosage
import com.vyvyan.badminton.ui.drills.drillTagLabels

@Composable
private fun SheetTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp).semantics { heading() },
    )
}

@Composable
private fun SheetHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
    )
}

/** Library drills; tapping one adds it to the day and closes the sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDrillSheet(library: List<Drill>, onAdd: (Drill) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        SheetTitle(stringResource(R.string.day_add_drill_title))
        if (library.isEmpty()) {
            SheetHint(stringResource(R.string.day_library_empty))
            return@ModalBottomSheet
        }
        LazyColumn(Modifier.padding(bottom = 16.dp)) {
            items(library, key = { it.id }) { drill ->
                // Leaves out a tag that just repeats the drill's name (e.g. "Smash" · Smash).
                val details = drillTagLabels(drill).filterNot { it.equals(drill.name.trim(), ignoreCase = true) } +
                    listOfNotNull(drillDosage(drill.defaultDurationMin, drill.defaultReps))
                ListItem(
                    headlineContent = { Text(drill.name) },
                    supportingContent = details.takeIf { it.isNotEmpty() }?.let { { Text(it.joinToString(" · ")) } },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.clickable { onAdd(drill) },
                )
            }
        }
    }
}

/** Everyone with a checkbox. Unchecking a trainee who is already marked asks first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignSheet(
    trainees: List<Trainee>,
    assigned: List<AssignedTrainee>,
    onSetAssigned: (traineeId: Long, assigned: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var confirmUnassign by rememberSaveable { mutableStateOf<Long?>(null) }
    val assignedById = assigned.associateBy { it.trainee.id }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        SheetTitle(stringResource(R.string.day_assign_title))
        if (trainees.isEmpty()) {
            SheetHint(stringResource(R.string.day_no_trainees_yet))
            return@ModalBottomSheet
        }
        LazyColumn(Modifier.padding(bottom = 16.dp)) {
            items(trainees, key = { it.id }) { trainee ->
                val current = assignedById[trainee.id]
                ListItem(
                    leadingContent = { StickerAvatar(Stickers.fromKey(trainee.avatarKey), size = 40.dp, decorative = true) },
                    headlineContent = { Text(trainee.name) },
                    trailingContent = { Checkbox(checked = current != null, onCheckedChange = null) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.toggleable(value = current != null, role = Role.Checkbox) { checked ->
                        when {
                            checked -> onSetAssigned(trainee.id, true)
                            current?.attendance == Attendance.Unmarked ->
                                onSetAssigned(trainee.id, false)
                            else -> confirmUnassign = trainee.id
                        }
                    },
                )
            }
        }
    }

    confirmUnassign?.let { id ->
        val name = assignedById[id]?.trainee?.name.orEmpty()
        AlertDialog(
            onDismissRequest = { confirmUnassign = null },
            title = { Text(stringResource(R.string.day_unassign_title, name)) },
            text = { Text(stringResource(R.string.day_unassign_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSetAssigned(id, false)
                        confirmUnassign = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.action_unassign)) }
            },
            dismissButton = { TextButton(onClick = { confirmUnassign = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/** Minutes, reps and notes for one planned drill, or remove it from the day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPlannedDrillSheet(
    drill: PlannedDrill,
    onSave: (minutes: Int?, reps: Int?, notes: String?) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var minutes by rememberSaveable(drill.id) { mutableStateOf(drill.durationMin?.toString().orEmpty()) }
    var reps by rememberSaveable(drill.id) { mutableStateOf(drill.reps?.toString().orEmpty()) }
    var notes by rememberSaveable(drill.id) { mutableStateOf(drill.notes.orEmpty()) }
    val digits = { text: String -> text.filter(Char::isDigit).take(3) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        SheetTitle(drill.drillName)
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).imePadding(),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                NumberField(minutes, { minutes = digits(it) }, R.string.drill_minutes_label, Modifier.weight(1f))
                NumberField(reps, { reps = digits(it) }, R.string.drill_reps_label, Modifier.weight(1f))
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.day_notes_label)) },
                minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onRemove,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.day_remove_drill)) }
                Button(
                    onClick = {
                        onSave(minutes.toIntOrNull()?.takeIf { it > 0 }, reps.toIntOrNull()?.takeIf { it > 0 }, notes)
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.action_save)) }
            }
        }
    }
}
