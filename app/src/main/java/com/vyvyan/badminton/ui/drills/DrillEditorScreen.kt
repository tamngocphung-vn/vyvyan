package com.vyvyan.badminton.ui.drills

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.DrillFormat
import com.vyvyan.badminton.domain.model.Level
import com.vyvyan.badminton.ui.components.NumberField
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import com.vyvyan.badminton.ui.trainees.labelRes

@Composable
fun DrillEditorRoute(
    onClose: () -> Unit,
    viewModel: DrillEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.isDone) { if (uiState.isDone) onClose() }
    DrillEditorScreen(
        uiState = uiState,
        onClose = onClose,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onAnswerPastSessions = viewModel::saveWithPastSessions,
        onCancelPastSessions = viewModel::cancelPastSessionsQuestion,
        onNameChange = viewModel::onNameChange,
        onSkillToggle = viewModel::onSkillToggle,
        onLevelToggle = viewModel::onLevelToggle,
        onFormatToggle = viewModel::onFormatToggle,
        onMinutesChange = viewModel::onMinutesChange,
        onRepsChange = viewModel::onRepsChange,
        onDescriptionChange = viewModel::onDescriptionChange,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrillEditorScreen(
    uiState: DrillEditorUiState,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    /** True also corrects the skills in past sessions; false changes them only from now on. */
    onAnswerPastSessions: (Boolean) -> Unit,
    onCancelPastSessions: () -> Unit,
    onNameChange: (String) -> Unit,
    onSkillToggle: (DrillCategory) -> Unit,
    onLevelToggle: (Level) -> Unit,
    onFormatToggle: (DrillFormat) -> Unit,
    onMinutesChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            VyvyanTopBar(
                title = stringResource(if (uiState.isNew) R.string.drill_editor_new_title else R.string.drill_editor_edit_title),
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_close))
                    }
                },
                actions = {
                    TextButton(
                        onClick = onSave,
                        enabled = !uiState.isLoading,
                        colors = ButtonDefaults.textButtonColors(contentColor = VyvyanTheme.extraColors.headerAccent),
                    ) { Text(stringResource(R.string.action_save)) }
                },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) return@Scaffold
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = uiState.name,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.drill_name_label)) },
                isError = uiState.showNameError,
                supportingText = if (uiState.showNameError) {
                    { Text(stringResource(R.string.drill_name_error)) }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )

            TagLabel(stringResource(R.string.drill_skill_label))
            if (uiState.showSkillsError) {
                Text(
                    text = stringResource(R.string.drill_skill_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DrillCategory.entries.forEach { skill ->
                    TagChip(skill.labelRes, skill in uiState.skills) { onSkillToggle(skill) }
                }
            }

            TagLabel(stringResource(R.string.drill_level_label))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Level.entries.forEach { level ->
                    TagChip(level.labelRes, level == uiState.level) { onLevelToggle(level) }
                }
            }

            TagLabel(stringResource(R.string.drill_format_label))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DrillFormat.entries.forEach { format ->
                    TagChip(format.labelRes, format in uiState.formats) { onFormatToggle(format) }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                NumberField(uiState.minutes, onMinutesChange, R.string.drill_minutes_label, Modifier.weight(1f))
                NumberField(uiState.reps, onRepsChange, R.string.drill_reps_label, Modifier.weight(1f))
            }

            OutlinedTextField(
                value = uiState.description,
                onValueChange = onDescriptionChange,
                label = { Text(stringResource(R.string.drill_description_label)) },
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )

            if (!uiState.isNew) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
                    Text(stringResource(R.string.drill_delete), Modifier.padding(start = 8.dp))
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.drill_delete_title)) },
            text = { Text(stringResource(R.string.drill_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    uiState.pastSessionsToFix?.let { count ->
        AlertDialog(
            onDismissRequest = onCancelPastSessions,
            title = { Text(stringResource(R.string.drill_past_title)) },
            text = { Text(pluralStringResource(R.plurals.drill_past_body, count, uiState.name.trim(), count)) },
            confirmButton = {
                TextButton(onClick = { onAnswerPastSessions(true) }) { Text(stringResource(R.string.drill_past_update)) }
            },
            dismissButton = {
                TextButton(onClick = { onAnswerPastSessions(false) }) { Text(stringResource(R.string.drill_past_keep)) }
            },
        )
    }
}

@Composable
private fun TagLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
}

@Composable
private fun TagChip(@StringRes labelRes: Int, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(stringResource(labelRes)) })
}

@PreviewLightDark
@Composable
private fun DrillEditorPreview() {
    VyvyanTheme {
        DrillEditorScreen(
            uiState = DrillEditorUiState(
                isNew = false,
                isLoading = false,
                name = "Smash",
                skills = setOf(DrillCategory.Smash),
                level = Level.Intermediate,
                minutes = "10",
                description = "Steep, powerful attacking shots from above the head.",
            ),
            onClose = {}, onSave = {}, onDelete = {}, onAnswerPastSessions = {}, onCancelPastSessions = {}, onNameChange = {}, onSkillToggle = {}, onLevelToggle = {}, onFormatToggle = {},
            onMinutesChange = {}, onRepsChange = {}, onDescriptionChange = {},
        )
    }
}
