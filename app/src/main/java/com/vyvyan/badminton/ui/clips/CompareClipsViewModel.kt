package com.vyvyan.badminton.ui.clips

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.ClipAlignment
import com.vyvyan.badminton.domain.clipAlignment
import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.repository.ClipRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class CompareClipsUiState(
    val isLoading: Boolean = true,
    val older: Clip? = null,
    val newer: Clip? = null,
    val alignment: ClipAlignment? = null,
    /** A clip is gone or lost its mark: the screen should close. */
    val isGone: Boolean = false,
)

@HiltViewModel
class CompareClipsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    clips: ClipRepository,
) : ViewModel() {

    val uiState: StateFlow<CompareClipsUiState> = combine(
        clips.observe(checkNotNull(savedStateHandle[FIRST_CLIP_ID_ARG])),
        clips.observe(checkNotNull(savedStateHandle[SECOND_CLIP_ID_ARG])),
    ) { first, second ->
        val alignment = if (first != null && second != null) clipAlignment(first, second) else null
        if (first == null || second == null || alignment == null) {
            CompareClipsUiState(isLoading = false, isGone = true)
        } else {
            val (older, newer) = listOf(first, second).sortedWith(compareBy<Clip> { it.recordedOn }.thenBy { it.id })
            CompareClipsUiState(isLoading = false, older = older, newer = newer, alignment = alignment)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CompareClipsUiState())

    companion object {
        const val FIRST_CLIP_ID_ARG = "firstClipId"
        const val SECOND_CLIP_ID_ARG = "secondClipId"
    }
}
