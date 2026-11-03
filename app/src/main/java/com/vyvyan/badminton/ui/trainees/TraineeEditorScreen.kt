package com.vyvyan.badminton.ui.trainees

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.Hand
import com.vyvyan.badminton.domain.model.Level
import com.vyvyan.badminton.ui.components.AvatarPickerSheet
import com.vyvyan.badminton.ui.components.StickerAvatar
import com.vyvyan.badminton.ui.components.Stickers
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.theme.VyvyanTheme

@Composable
fun TraineeEditorRoute(
    onClose: () -> Unit,
    viewModel: TraineeEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.isDone) { if (uiState.isDone) onClose() }
    TraineeEditorScreen(
        uiState = uiState,
        actions = TraineeEditorActions(
            onClose = onClose,
            onSave = viewModel::save,
            onDelete = viewModel::delete,
            onNameChange = viewModel::onNameChange,
            onNicknameChange = viewModel::onNicknameChange,
            onBirthYearChange = viewModel::onBirthYearChange,
            onLevelChange = viewModel::onLevelChange,
            onHandChange = viewModel::onHandChange,
            onAvatarChange = viewModel::onAvatarChange,
        ),
    )
}

/** Grouped so the screen signature stays readable. */
data class TraineeEditorActions(
    val onClose: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onNameChange: (String) -> Unit = {},
    val onNicknameChange: (String) -> Unit = {},
    val onBirthYearChange: (String) -> Unit = {},
    val onLevelChange: (Level) -> Unit = {},
    val onHandChange: (Hand) -> Unit = {},
    val onAvatarChange: (String) -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TraineeEditorScreen(
    uiState: TraineeEditorUiState,
    actions: TraineeEditorActions,
    modifier: Modifier = Modifier,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var pickingAvatar by rememberSaveable { mutableStateOf(false) }
    val avatar = Stickers.fromKey(uiState.avatarKey)

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            VyvyanTopBar(
                title = stringResource(if (uiState.isNew) R.string.trainee_editor_new_title else R.string.trainee_editor_edit_title),
                navigationIcon = {
                    IconButton(onClick = actions.onClose) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_close))
                    }
                },
                actions = {
                    TextButton(
                        onClick = actions.onSave,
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
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                StickerAvatar(
                    sticker = avatar,
                    size = 112.dp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClickLabel = stringResource(R.string.trainee_change_avatar)) {
                            pickingAvatar = true
                        },
                )
                TextButton(onClick = { pickingAvatar = true }) { Text(stringResource(R.string.trainee_change_avatar)) }
            }

            OutlinedTextField(
                value = uiState.name,
                onValueChange = actions.onNameChange,
                label = { Text(stringResource(R.string.trainee_name_label)) },
                isError = uiState.showNameError,
                supportingText = if (uiState.showNameError) {
                    { Text(stringResource(R.string.trainee_name_error)) }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = uiState.nickname,
                onValueChange = actions.onNicknameChange,
                label = { Text(stringResource(R.string.trainee_nickname_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = uiState.birthYear,
                onValueChange = actions.onBirthYearChange,
                label = { Text(stringResource(R.string.trainee_birth_year_label)) },
                isError = uiState.showBirthYearError,
                supportingText = if (uiState.showBirthYearError) {
                    { Text(stringResource(R.string.trainee_birth_year_error, uiState.minBirthYear, uiState.maxBirthYear)) }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )

            SectionLabel(stringResource(R.string.trainee_level_label))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Level.entries.forEachIndexed { index, level ->
                    SegmentedButton(
                        selected = level == uiState.level,
                        onClick = { actions.onLevelChange(level) },
                        shape = SegmentedButtonDefaults.itemShape(index, Level.entries.size),
                    ) { Text(stringResource(level.labelRes), maxLines = 1) }
                }
            }

            SectionLabel(stringResource(R.string.trainee_hand_label))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Hand.entries.forEachIndexed { index, hand ->
                    SegmentedButton(
                        selected = hand == uiState.hand,
                        onClick = { actions.onHandChange(hand) },
                        shape = SegmentedButtonDefaults.itemShape(index, Hand.entries.size),
                    ) { Text(stringResource(hand.labelRes)) }
                }
            }

            if (!uiState.isNew) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
                    Text(stringResource(R.string.trainee_delete), Modifier.padding(start = 8.dp))
                }
            }
        }
    }

    if (pickingAvatar) {
        AvatarPickerSheet(
            title = stringResource(R.string.trainee_avatar_picker_title),
            selectedKey = uiState.avatarKey,
            onPick = {
                actions.onAvatarChange(it)
                pickingAvatar = false
            },
            onDismiss = { pickingAvatar = false },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.trainee_delete_title, uiState.name.trim())) },
            text = { Text(stringResource(R.string.trainee_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        actions.onDelete()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
}

@PreviewLightDark
@Composable
private fun TraineeEditorPreview() {
    VyvyanTheme {
        TraineeEditorScreen(
            uiState = TraineeEditorUiState(
                isNew = false,
                isLoading = false,
                name = "Vivian",
                nickname = "Vi",
                birthYear = "2017",
                avatarKey = "eevee",
                minBirthYear = 1900,
                maxBirthYear = 2026,
            ),
            actions = TraineeEditorActions(),
        )
    }
}
