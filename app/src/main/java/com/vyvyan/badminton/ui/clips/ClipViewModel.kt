package com.vyvyan.badminton.ui.clips

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.repository.ClipRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ClipUiState(
    val isLoading: Boolean = true,
    val clip: Clip? = null,
    /** The clip no longer exists: the screen should close. */
    val isGone: Boolean = false,
)

@HiltViewModel
class ClipViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val clips: ClipRepository,
) : ViewModel() {

    private val clipId: Long = checkNotNull(savedStateHandle[CLIP_ID_ARG])

    val uiState: StateFlow<ClipUiState> = clips.observe(clipId)
        .map { clip -> if (clip == null) ClipUiState(isLoading = false, isGone = true) else ClipUiState(isLoading = false, clip = clip) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClipUiState())

    fun markHit(positionMs: Long) {
        val clip = uiState.value.clip ?: return
        viewModelScope.launch { clips.setHit(clip.id, positionMs.coerceIn(0, clip.durationMs)) }
    }

    fun setShot(shot: ClipShot) {
        viewModelScope.launch { clips.setShot(clipId, shot) }
    }

    fun delete() {
        viewModelScope.launch { clips.delete(clipId) }
    }

    companion object {
        const val CLIP_ID_ARG = "clipId"
    }
}
