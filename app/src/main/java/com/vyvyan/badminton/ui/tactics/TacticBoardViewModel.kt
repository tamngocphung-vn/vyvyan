package com.vyvyan.badminton.ui.tactics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.Formation
import com.vyvyan.badminton.domain.clampToBoard
import com.vyvyan.badminton.domain.continued
import com.vyvyan.badminton.domain.withArrow
import com.vyvyan.badminton.domain.withPlayerAt
import com.vyvyan.badminton.domain.withShuttleAt
import com.vyvyan.badminton.domain.model.ArrowKind
import com.vyvyan.badminton.domain.model.CourtArrow
import com.vyvyan.badminton.domain.model.CourtPoint
import com.vyvyan.badminton.domain.model.TacticFrame
import com.vyvyan.badminton.domain.model.TacticMode
import com.vyvyan.badminton.domain.model.TacticPlay
import com.vyvyan.badminton.domain.repository.TacticRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

/** What a drag on the court does. */
enum class BoardTool {
    Move,

    /** From a player it's a run, from the shuttle a shot. */
    Arrow,
}

/** The parts of a play that are saved, to tell whether anything changed. */
data class PlayDraft(val name: String, val mode: TacticMode, val frames: List<TacticFrame>)

data class TacticBoardUiState(
    val isNew: Boolean,
    val isLoading: Boolean = !isNew,
    val draft: PlayDraft = newDraft(TacticMode.Doubles),
    val frameIndex: Int = 0,
    val tool: BoardTool = BoardTool.Move,
    /** Reset puts the dots back here. */
    val formation: Formation = Formation.starting(draft.mode),
    val isPlaying: Boolean = false,
    /** Only the court and a strip to step through the frames, for talking a play through. Dragging still edits. */
    val isFocused: Boolean = false,
    val hasChanges: Boolean = false,
    /** The name dialog is open; [saveAfterName] saves once it's confirmed. */
    val isNaming: Boolean = false,
    val saveAfterName: Boolean = false,
    /** Switching to this mode replaces several frames, so the coach is asked first. */
    val modeToConfirm: TacticMode? = null,
    /** Saved, deleted or not found: the screen should close. */
    val isDone: Boolean = false,
) {
    val frame: TacticFrame get() = draft.frames[frameIndex]
}

private fun newDraft(mode: TacticMode) = PlayDraft(name = "", mode = mode, frames = listOf(Formation.starting(mode).frame()))

/**
 * The tactics board for one play (route `tactics/board?playId=`, 0 for a new one). Changes stay here until Save.
 */
@HiltViewModel
class TacticBoardViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: TacticRepository,
) : ViewModel() {

    private var playId: Long = savedStateHandle[PLAY_ID_ARG] ?: 0L

    /** As last saved (or as a new play starts), to tell whether anything changed. */
    private var saved: PlayDraft = newDraft(TacticMode.Doubles)

    private val _uiState = MutableStateFlow(TacticBoardUiState(isNew = playId == 0L))
    val uiState: StateFlow<TacticBoardUiState> = _uiState.asStateFlow()

    init {
        if (playId != 0L) {
            viewModelScope.launch {
                val play = repository.get(playId)
                if (play == null || play.frames.isEmpty()) {
                    _uiState.update { it.copy(isLoading = false, isDone = true) }
                } else {
                    saved = PlayDraft(play.name, play.mode, play.frames)
                    _uiState.update { it.copy(isLoading = false, draft = saved, formation = Formation.starting(play.mode)) }
                }
            }
        }
    }

    private fun editDraft(change: (PlayDraft) -> PlayDraft) = _uiState.update {
        val draft = change(it.draft)
        it.copy(draft = draft, hasChanges = draft != saved)
    }

    private fun editFrame(change: (TacticFrame) -> TacticFrame) {
        val index = _uiState.value.frameIndex
        editDraft { draft -> draft.copy(frames = draft.frames.toMutableList().also { it[index] = change(it[index]) }) }
    }

    /** The dot's arrow moves with it. */
    fun movePlayer(index: Int, to: CourtPoint) = editFrame { it.withPlayerAt(index, to.clampToBoard()) }

    fun moveShuttle(to: CourtPoint) = editFrame { it.withShuttleAt(to.clampToBoard()) }

    fun selectTool(tool: BoardTool) = _uiState.update { it.copy(tool = tool) }

    /** One arrow per dot: a new arrow from a dot replaces the one it had. */
    fun addArrow(from: CourtPoint, to: CourtPoint, kind: ArrowKind) {
        if (_uiState.value.tool != BoardTool.Arrow) return
        editFrame { it.withArrow(CourtArrow(from.clampToBoard(), to.clampToBoard(), kind)) }
    }

    fun removeLastArrow() = editFrame { it.copy(arrows = it.arrows.dropLast(1)) }

    /** Sets the dots of this frame; its arrows go, because they pointed from the old spots. */
    fun applyFormation(formation: Formation) {
        if (formation.mode != _uiState.value.draft.mode) return
        _uiState.update { it.copy(formation = formation) }
        editFrame { formation.frame() }
    }

    fun resetFrame() = applyFormation(_uiState.value.formation)

    /** With one frame the switch is immediate; with more, the coach confirms first because the frames go. */
    fun switchMode(mode: TacticMode) {
        val state = _uiState.value
        if (mode == state.draft.mode) return
        if (state.draft.frames.size > 1) _uiState.update { it.copy(modeToConfirm = mode) } else confirmMode(mode)
    }

    fun confirmMode(mode: TacticMode) {
        val formation = Formation.starting(mode)
        _uiState.update { it.copy(modeToConfirm = null, frameIndex = 0, formation = formation) }
        editDraft { it.copy(mode = mode, frames = listOf(formation.frame())) }
    }

    fun cancelMode() = _uiState.update { it.copy(modeToConfirm = null) }

    fun selectFrame(index: Int) = _uiState.update {
        if (index in it.draft.frames.indices && !it.isPlaying) it.copy(frameIndex = index) else it
    }

    /** Adds a frame after this one, starting where this one's arrows lead. */
    fun addFrame() {
        val index = _uiState.value.frameIndex
        editDraft { draft -> draft.copy(frames = draft.frames.toMutableList().also { it.add(index + 1, it[index].continued()) }) }
        _uiState.update { it.copy(frameIndex = index + 1) }
    }

    fun deleteFrame() {
        val state = _uiState.value
        if (state.draft.frames.size <= 1) return
        val index = state.frameIndex
        editDraft { draft -> draft.copy(frames = draft.frames.toMutableList().also { it.removeAt(index) }) }
        _uiState.update { it.copy(frameIndex = (index - 1).coerceAtLeast(0)) }
    }

    /** Focus drags dots, so it switches to the move tool. */
    fun setFocused(focused: Boolean) = _uiState.update {
        if (focused) it.copy(isFocused = true, tool = BoardTool.Move) else it.copy(isFocused = false)
    }

    /** Plays on from the frame shown (after a Stop, say); from the last frame it starts over at frame 1. */
    fun play() = _uiState.update {
        when {
            it.draft.frames.size <= 1 -> it
            it.frameIndex >= it.draft.frames.lastIndex -> it.copy(isPlaying = true, frameIndex = 0)
            else -> it.copy(isPlaying = true)
        }
    }

    /** Playing ended or was stopped on [frameIndex]. */
    fun stopPlaying(frameIndex: Int) = _uiState.update {
        it.copy(isPlaying = false, frameIndex = frameIndex.coerceIn(it.draft.frames.indices))
    }

    fun startRename() = _uiState.update { it.copy(isNaming = true, saveAfterName = false) }

    fun cancelRename() = _uiState.update { it.copy(isNaming = false, saveAfterName = false) }

    fun rename(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val thenSave = _uiState.value.saveAfterName
        _uiState.update { it.copy(isNaming = false, saveAfterName = false) }
        editDraft { it.copy(name = trimmed) }
        if (thenSave) save()
    }

    /** A play needs a name, so a new one asks for it first. */
    fun save() {
        val state = _uiState.value
        if (state.draft.name.isBlank()) {
            _uiState.update { it.copy(isNaming = true, saveAfterName = true) }
            return
        }
        val draft = state.draft
        viewModelScope.launch {
            // The repository stamps the save time.
            playId = repository.save(TacticPlay(playId, draft.name, draft.mode, draft.frames, Instant.EPOCH))
            savedStateHandle[PLAY_ID_ARG] = playId // so a recreated screen reopens this play, not a new one
            saved = draft
            _uiState.update { it.copy(isNew = false, hasChanges = it.draft != saved) }
        }
    }

    /**
     * Saves the play as shown, unsaved changes included, as a new play called [copyName], and goes on editing the
     * copy. The original stays as last saved. The name dialog opens, because a long name hides the "(copy)" and the
     * variant usually wants its own name; cancelling keeps [copyName].
     */
    fun duplicate(copyName: String) {
        val state = _uiState.value
        if (state.isNew || state.isLoading || state.isPlaying) return
        val draft = state.draft.copy(name = copyName.trim().ifEmpty { state.draft.name })
        viewModelScope.launch {
            playId = repository.save(TacticPlay(0, draft.name, draft.mode, draft.frames, Instant.EPOCH))
            savedStateHandle[PLAY_ID_ARG] = playId
            saved = draft
            _uiState.update { it.copy(draft = draft, hasChanges = false, isNaming = true, saveAfterName = true) }
        }
    }

    fun delete() {
        viewModelScope.launch {
            if (playId != 0L) repository.delete(playId)
            _uiState.update { it.copy(isDone = true) }
        }
    }

    companion object {
        const val PLAY_ID_ARG = "playId"
    }
}
