package com.vyvyan.badminton.ui.tactics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.model.TacticPlay
import com.vyvyan.badminton.domain.repository.TacticRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class TacticsUiState(
    val isLoading: Boolean = true,
    /** Most recently saved first. */
    val plays: List<TacticPlay> = emptyList(),
)

/** The Tactics tab: the coach's saved plays. */
@HiltViewModel
class TacticsViewModel @Inject constructor(repository: TacticRepository) : ViewModel() {
    val uiState: StateFlow<TacticsUiState> = repository.observeAll()
        .map { TacticsUiState(isLoading = false, plays = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TacticsUiState())
}
