package com.vyvyan.badminton.ui.tactics

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.Formation
import com.vyvyan.badminton.domain.model.ArrowKind
import com.vyvyan.badminton.domain.model.CourtPoint
import com.vyvyan.badminton.domain.model.TacticFrame
import com.vyvyan.badminton.domain.model.TacticMode
import com.vyvyan.badminton.domain.playedTowards
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import kotlinx.coroutines.delay

@Composable
fun TacticBoardRoute(onClose: () -> Unit, viewModel: TacticBoardViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.isDone) { if (uiState.isDone) onClose() }
    TacticBoardScreen(
        uiState = uiState,
        onClose = onClose,
        actions = TacticBoardActions(
            onMovePlayer = viewModel::movePlayer,
            onMoveShuttle = viewModel::moveShuttle,
            onAddArrow = viewModel::addArrow,
            onRemoveLastArrow = viewModel::removeLastArrow,
            onSelectTool = viewModel::selectTool,
            onApplyFormation = viewModel::applyFormation,
            onReset = viewModel::resetFrame,
            onSwitchMode = viewModel::switchMode,
            onConfirmMode = viewModel::confirmMode,
            onCancelMode = viewModel::cancelMode,
            onSelectFrame = viewModel::selectFrame,
            onAddFrame = viewModel::addFrame,
            onDeleteFrame = viewModel::deleteFrame,
            onPlay = viewModel::play,
            onSetFocused = viewModel::setFocused,
            onStopPlaying = viewModel::stopPlaying,
            onStartRename = viewModel::startRename,
            onRename = viewModel::rename,
            onCancelRename = viewModel::cancelRename,
            onSave = viewModel::save,
            onDuplicate = viewModel::duplicate,
            onDelete = viewModel::delete,
        ),
    )
}

/** Grouped so the screen signature stays readable. */
data class TacticBoardActions(
    val onMovePlayer: (Int, CourtPoint) -> Unit = { _, _ -> },
    val onMoveShuttle: (CourtPoint) -> Unit = {},
    val onAddArrow: (CourtPoint, CourtPoint, ArrowKind) -> Unit = { _, _, _ -> },
    val onRemoveLastArrow: () -> Unit = {},
    val onSelectTool: (BoardTool) -> Unit = {},
    val onApplyFormation: (Formation) -> Unit = {},
    val onReset: () -> Unit = {},
    val onSwitchMode: (TacticMode) -> Unit = {},
    val onConfirmMode: (TacticMode) -> Unit = {},
    val onCancelMode: () -> Unit = {},
    val onSelectFrame: (Int) -> Unit = {},
    val onAddFrame: () -> Unit = {},
    val onDeleteFrame: () -> Unit = {},
    val onPlay: () -> Unit = {},
    val onSetFocused: (Boolean) -> Unit = {},
    /** Playing ended or was stopped on this frame. */
    val onStopPlaying: (Int) -> Unit = {},
    val onStartRename: () -> Unit = {},
    val onRename: (String) -> Unit = {},
    val onCancelRename: () -> Unit = {},
    val onSave: () -> Unit = {},
    /** Gets the copy's name. */
    val onDuplicate: (String) -> Unit = {},
    val onDelete: () -> Unit = {},
)

/** How long a frame stays still while playing, and how long the dots take to move to the next one. */
private const val HOLD_MS = 900L
private const val MOVE_MS = 1_500

@Composable
fun TacticBoardScreen(uiState: TacticBoardUiState, onClose: () -> Unit, actions: TacticBoardActions, modifier: Modifier = Modifier) {
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val tryClose = { if (uiState.hasChanges) confirmDiscard = true else onClose() }
    BackHandler(enabled = uiState.hasChanges) { confirmDiscard = true }
    // Registered later, so in focus Back leaves focus before it would close the board.
    BackHandler(enabled = uiState.isFocused) { actions.onSetFocused(false) }

    // Playing: each frame is held with its arrows, then the shuttle flies and the players follow, arrows hidden.
    var shown by remember { mutableStateOf<TacticFrame?>(null) }
    var playingIndex by remember { mutableIntStateOf(0) }
    val stopPlaying by rememberUpdatedState(actions.onStopPlaying)
    LaunchedEffect(uiState.isPlaying) {
        if (!uiState.isPlaying) {
            shown = null
            return@LaunchedEffect
        }
        val frames = uiState.draft.frames
        for (i in uiState.frameIndex..frames.lastIndex) {
            playingIndex = i
            shown = frames[i]
            delay(HOLD_MS)
            if (i == frames.lastIndex) break
            // Linear here: playedTowards eases the shuttle and the players on their own timings.
            Animatable(0f).animateTo(1f, tween(MOVE_MS, easing = LinearEasing)) {
                shown = frames[i].playedTowards(frames[i + 1], value)
            }
        }
        stopPlaying(frames.lastIndex)
    }
    val board = BoardView(
        frame = shown ?: uiState.frame,
        frameIndex = if (uiState.isPlaying) playingIndex else uiState.frameIndex,
    )

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (!uiState.isFocused) VyvyanTopBar(
                title = uiState.draft.name.ifBlank { stringResource(R.string.tactics_new_play) },
                overline = stringResource(uiState.draft.mode.labelRes),
                navigationIcon = {
                    IconButton(onClick = tryClose) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_close))
                    }
                },
                actions = {
                    IconButton(onClick = { actions.onSetFocused(true) }, enabled = !uiState.isLoading) {
                        Icon(painterResource(R.drawable.ic_focus), contentDescription = stringResource(R.string.tactics_focus))
                    }
                    TextButton(
                        onClick = actions.onSave,
                        enabled = !uiState.isLoading && (uiState.isNew || uiState.hasChanges),
                        colors = ButtonDefaults.textButtonColors(contentColor = VyvyanTheme.extraColors.headerAccent),
                    ) { Text(stringResource(R.string.action_save)) }
                    PlayMenu(uiState, actions, onDelete = { confirmDelete = true })
                },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) return@Scaffold
        if (uiState.isFocused) {
            FocusBoard(uiState, board, actions, Modifier.padding(innerPadding).fillMaxSize())
            return@Scaffold
        }
        BoxWithConstraints(Modifier.padding(innerPadding).fillMaxSize().navigationBarsPadding().imePadding()) {
            if (maxWidth > maxHeight) {
                // On its side: the court on the left, the controls in a column on the right.
                Row(Modifier.fillMaxSize()) {
                    Court(uiState, board, actions, Modifier.weight(1f).fillMaxHeight().padding(8.dp))
                    Column(
                        Modifier.width(320.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ModeRow(uiState, actions)
                        ToolRow(uiState, actions)
                        FrameRow(uiState, board, actions)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeRow(uiState, actions)
                    Court(uiState, board, actions, Modifier.weight(1f).fillMaxWidth())
                    ToolRow(uiState, actions)
                    FrameRow(uiState, board, actions)
                }
            }
        }
    }

    if (uiState.isNaming) NameDialog(uiState.draft.name, actions.onRename, actions.onCancelRename)
    uiState.modeToConfirm?.let { mode ->
        val modeName = stringResource(mode.labelRes)
        AlertDialog(
            onDismissRequest = actions.onCancelMode,
            title = { Text(stringResource(R.string.tactics_mode_title, modeName)) },
            text = { Text(stringResource(R.string.tactics_mode_body)) },
            confirmButton = { TextButton(onClick = { actions.onConfirmMode(mode) }) { Text(stringResource(R.string.tactics_mode_switch)) } },
            dismissButton = { TextButton(onClick = actions.onCancelMode) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.tactics_discard_title)) },
            text = { Text(stringResource(R.string.tactics_discard_body)) },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; onClose() }) { Text(stringResource(R.string.tactics_discard)) }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.tactics_keep_editing)) } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.tactics_delete_title)) },
            text = { Text(stringResource(R.string.tactics_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = { confirmDelete = false; actions.onDelete() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/** What the board shows right now: the selected frame, or the one being played. */
private data class BoardView(val frame: TacticFrame, val frameIndex: Int)

/** Rename, and for a saved play Duplicate and Delete: kept off the top bar so the play's name has room. */
@Composable
private fun PlayMenu(uiState: TacticBoardUiState, actions: TacticBoardActions, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, enabled = !uiState.isLoading) {
            Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.tactics_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.tactics_rename)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_edit), contentDescription = null) },
                onClick = { open = false; actions.onStartRename() },
            )
            if (!uiState.isNew) {
                val copyName = stringResource(R.string.tactics_copy_name, uiState.draft.name)
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.tactics_duplicate)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_copy), contentDescription = null) },
                    enabled = !uiState.isPlaying,
                    onClick = { open = false; actions.onDuplicate(copyName) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.tactics_delete)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
                    onClick = { open = false; onDelete() },
                )
            }
        }
    }
}

@Composable
private fun Court(uiState: TacticBoardUiState, board: BoardView, actions: TacticBoardActions, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        CourtBoard(
            frame = board.frame,
            mode = uiState.draft.mode,
            tool = uiState.tool.takeUnless { uiState.isPlaying },
            onMovePlayer = actions.onMovePlayer,
            onMoveShuttle = actions.onMoveShuttle,
            onAddArrow = actions.onAddArrow,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
        TeamLegend(uiState.draft.mode)
    }
}

/** Colour and letters of each team, so neither depends on colour alone. */
@Composable
private fun TeamLegend(mode: TacticMode) {
    val colors = VyvyanTheme.extraColors.board
    val labels = playerLabels(mode)
    val ours = labels.take(mode.playersPerSide).joinToString(", ")
    val theirs = labels.drop(mode.playersPerSide).joinToString(", ")
    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendItem(colors.ourTeam, "${stringResource(R.string.tactics_our_team)} ($ours)")
        LegendItem(colors.opponents, "${stringResource(R.string.tactics_opponents)} ($theirs)")
    }
}

@Composable
private fun LegendItem(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(12.dp).background(color, CircleShape))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ModeRow(uiState: TacticBoardUiState, actions: TacticBoardActions) {
    val enabled = !uiState.isPlaying
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
            TacticMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = mode == uiState.draft.mode,
                    onClick = { actions.onSwitchMode(mode) },
                    enabled = enabled,
                    shape = SegmentedButtonDefaults.itemShape(index, TacticMode.entries.size),
                    icon = {},
                    label = { Text(stringResource(mode.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
        FormationMenu(uiState, actions, enabled)
        IconButton(onClick = actions.onReset, enabled = enabled) {
            Icon(painterResource(R.drawable.ic_restart), contentDescription = stringResource(R.string.tactics_reset))
        }
    }
}

@Composable
private fun FormationMenu(uiState: TacticBoardUiState, actions: TacticBoardActions, enabled: Boolean) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, enabled = enabled) { Text(stringResource(R.string.tactics_formation), maxLines = 1) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Formation.forMode(uiState.draft.mode).forEach { formation ->
                DropdownMenuItem(
                    text = { Text(stringResource(formation.labelRes)) },
                    onClick = {
                        open = false
                        actions.onApplyFormation(formation)
                    },
                )
            }
        }
    }
}

@Composable
private fun ToolRow(uiState: TacticBoardUiState, actions: TacticBoardActions) {
    val enabled = !uiState.isPlaying
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                BoardTool.entries.forEachIndexed { index, tool ->
                    SegmentedButton(
                        selected = tool == uiState.tool,
                        onClick = { actions.onSelectTool(tool) },
                        enabled = enabled,
                        shape = SegmentedButtonDefaults.itemShape(index, BoardTool.entries.size),
                        icon = {
                            Icon(
                                painterResource(if (tool == BoardTool.Move) R.drawable.ic_move_tool else R.drawable.ic_arrow_tool),
                                contentDescription = null,
                                modifier = Modifier.width(18.dp),
                            )
                        },
                        label = { Text(stringResource(tool.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
            IconButton(onClick = actions.onRemoveLastArrow, enabled = enabled && uiState.frame.arrows.isNotEmpty()) {
                Icon(painterResource(R.drawable.ic_undo), contentDescription = stringResource(R.string.tactics_remove_arrow))
            }
        }
        Text(
            text = stringResource(uiState.tool.hintRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FrameRow(uiState: TacticBoardUiState, board: BoardView, actions: TacticBoardActions) {
    val frames = uiState.draft.frames
    val listState = rememberLazyListState()
    LaunchedEffect(board.frameIndex) { listState.animateScrollToItem(board.frameIndex) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        LazyRow(
            state = listState,
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(end = 4.dp),
        ) {
            itemsIndexed(frames, key = { index, _ -> "frame-$index" }) { index, _ ->
                val description = stringResource(R.string.tactics_frame, index + 1)
                FilterChip(
                    selected = index == board.frameIndex,
                    onClick = { actions.onSelectFrame(index) },
                    enabled = !uiState.isPlaying || index == board.frameIndex,
                    label = { Text("${index + 1}") },
                    modifier = Modifier.semantics { contentDescription = description },
                )
            }
        }
        IconButton(onClick = actions.onAddFrame, enabled = !uiState.isPlaying) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.tactics_add_frame))
        }
        IconButton(onClick = actions.onDeleteFrame, enabled = !uiState.isPlaying && frames.size > 1) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.tactics_delete_frame))
        }
        PlayButton(uiState, board, actions)
    }
}

@Composable
private fun PlayButton(uiState: TacticBoardUiState, board: BoardView, actions: TacticBoardActions) {
    if (uiState.isPlaying) {
        Button(onClick = { actions.onStopPlaying(board.frameIndex) }) {
            Icon(painterResource(R.drawable.ic_pause), contentDescription = null)
            Text(stringResource(R.string.tactics_stop), Modifier.padding(start = 6.dp))
        }
    } else {
        Button(onClick = actions.onPlay, enabled = uiState.draft.frames.size > 1) {
            Icon(painterResource(R.drawable.ic_play), contentDescription = null)
            Text(stringResource(R.string.tactics_play), Modifier.padding(start = 6.dp))
        }
    }
}

/**
 * Focus: the court as large as it fits, the frame's note, and one strip to step through the frames and play them.
 * Dots can still be dragged, and that counts as an edit like on the full board.
 */
@Composable
private fun FocusBoard(uiState: TacticBoardUiState, board: BoardView, actions: TacticBoardActions, modifier: Modifier) {
    val frames = uiState.draft.frames
    val canStep = !uiState.isPlaying
    Column(modifier) {
        // The header band stays behind the status bar, whose icons are light everywhere in the app.
        Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(VyvyanTheme.extraColors.header))
        Column(
            Modifier.weight(1f).navigationBarsPadding().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CourtBoard(
                frame = board.frame,
                mode = uiState.draft.mode,
                tool = BoardTool.Move.takeUnless { uiState.isPlaying },
                onMovePlayer = actions.onMovePlayer,
                onMoveShuttle = actions.onMoveShuttle,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { actions.onSetFocused(false) }) {
                    Icon(painterResource(R.drawable.ic_focus_exit), contentDescription = stringResource(R.string.tactics_exit_focus))
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { actions.onSelectFrame(board.frameIndex - 1) }, enabled = canStep && board.frameIndex > 0) {
                    Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = stringResource(R.string.tactics_previous_frame))
                }
                Text(
                    text = stringResource(R.string.tactics_frame_of, board.frameIndex + 1, frames.size),
                    style = MaterialTheme.typography.labelLarge,
                )
                IconButton(onClick = { actions.onSelectFrame(board.frameIndex + 1) }, enabled = canStep && board.frameIndex < frames.lastIndex) {
                    Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = stringResource(R.string.tactics_next_frame))
                }
                Spacer(Modifier.weight(1f))
                PlayButton(uiState, board, actions)
            }
        }
    }
}

@Composable
private fun NameDialog(current: String, onRename: (String) -> Unit, onCancel: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.tactics_name_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.tactics_name_label)) },
            )
        },
        confirmButton = {
            TextButton(onClick = { onRename(name) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private val BoardTool.labelRes: Int
    get() = when (this) {
        BoardTool.Move -> R.string.tactics_tool_move
        BoardTool.Arrow -> R.string.tactics_tool_arrow
    }

private val BoardTool.hintRes: Int
    get() = when (this) {
        BoardTool.Move -> R.string.tactics_hint_move
        BoardTool.Arrow -> R.string.tactics_hint_arrow
    }

@PreviewLightDark
@Composable
private fun TacticBoardPreview() {
    val first = Formation.DoublesAttack.frame().copy(arrows = sampleArrows())
    VyvyanTheme {
        TacticBoardScreen(
            uiState = TacticBoardUiState(
                isNew = false,
                isLoading = false,
                draft = PlayDraft("Clear → attack", TacticMode.Doubles, listOf(first, Formation.DoublesDefence.frame())),
            ),
            onClose = {},
            actions = TacticBoardActions(),
        )
    }
}
