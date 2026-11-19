package com.vyvyan.badminton.ui.clips

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipDrawing
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.model.Sketch
import com.vyvyan.badminton.domain.near
import com.vyvyan.badminton.domain.repository.ClipRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

data class ClipUiState(
    val isLoading: Boolean = true,
    val clip: Clip? = null,
    /** What the coach drew, one entry per moment, earliest first. */
    val drawings: List<ClipDrawing> = emptyList(),
    /** The clip no longer exists: the screen should close. */
    val isGone: Boolean = false,
)

@HiltViewModel
class ClipViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val clips: ClipRepository,
) : ViewModel() {

    private val clipId: Long = checkNotNull(savedStateHandle[CLIP_ID_ARG])

    val uiState: StateFlow<ClipUiState> = combine(clips.observe(clipId), clips.observeDrawings(clipId)) { clip, drawings ->
        if (clip == null) ClipUiState(isLoading = false, isGone = true) else ClipUiState(isLoading = false, clip = clip, drawings = drawings)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClipUiState())

    fun markHit(positionMs: Long) {
        val clip = uiState.value.clip ?: return
        viewModelScope.launch { clips.setHit(clip.id, positionMs.coerceIn(0, clip.durationMs)) }
    }

    fun setShot(shot: ClipShot) {
        viewModelScope.launch { clips.setShot(clipId, shot) }
    }

    /** Drawing edits run one at a time, each on the latest saved drawings, so quick strokes don't overwrite each other. */
    private val drawingEdits = Mutex()

    /**
     * Changes what's drawn on the frame at [positionMs] (half a frame either side is [toleranceMs]). A new drawing
     * starts at [positionMs]; an existing one keeps its own moment.
     */
    private fun editDrawing(positionMs: Long, toleranceMs: Long, change: (List<Sketch>) -> List<Sketch>) {
        viewModelScope.launch {
            drawingEdits.withLock {
                val existing = clips.observeDrawings(clipId).first().near(positionMs, toleranceMs)
                val sketches = change(existing?.sketches.orEmpty())
                if (existing == null && sketches.isEmpty()) return@withLock
                clips.saveDrawing(clipId, existing?.positionMs ?: positionMs, sketches)
            }
        }
    }

    fun addSketch(positionMs: Long, toleranceMs: Long, sketch: Sketch) = editDrawing(positionMs, toleranceMs) { it + sketch }

    /** For dragging an angle's point after it's drawn. */
    fun replaceSketch(positionMs: Long, toleranceMs: Long, index: Int, sketch: Sketch) = editDrawing(positionMs, toleranceMs) { list ->
        if (index in list.indices) list.toMutableList().also { it[index] = sketch } else list
    }

    fun undoSketch(positionMs: Long, toleranceMs: Long) = editDrawing(positionMs, toleranceMs) { it.dropLast(1) }

    fun clearDrawing(positionMs: Long, toleranceMs: Long) = editDrawing(positionMs, toleranceMs) { emptyList() }

    fun delete() {
        viewModelScope.launch { clips.delete(clipId) }
    }

    companion object {
        const val CLIP_ID_ARG = "clipId"
    }
}
