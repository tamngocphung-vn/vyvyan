package com.vyvyan.badminton.ui.clips

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.repository.ClipRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ClipUiState(
    val isLoading: Boolean = true,
    val clip: Clip? = null,
    /** The trainee's other clips, same shot first, then newest first. */
    val otherClips: List<Clip> = emptyList(),
    /** The clip no longer exists: the screen should close. */
    val isGone: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ClipViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val clips: ClipRepository,
) : ViewModel() {

    private val clipId: Long = checkNotNull(savedStateHandle[CLIP_ID_ARG])

    val uiState: StateFlow<ClipUiState> = clips.observe(clipId)
        .flatMapLatest { clip ->
            if (clip == null) {
                flowOf(ClipUiState(isLoading = false, isGone = true))
            } else {
                clips.observeForTrainee(clip.traineeId).map { all ->
                    ClipUiState(
                        isLoading = false,
                        clip = clip,
                        otherClips = all.filter { it.id != clip.id }.sortedBy { it.shot != clip.shot },
                    )
                }
            }
        }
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
