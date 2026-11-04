package com.vyvyan.badminton.ui.drills

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.Level
import com.vyvyan.badminton.domain.repository.DrillRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** [level] is null for the drills that have no level yet. */
data class DrillGroup(val level: Level?, val drills: List<Drill>)

sealed interface DrillsUiState {
    data object Loading : DrillsUiState
    data class Ready(val groups: List<DrillGroup>) : DrillsUiState
}

@HiltViewModel
class DrillsViewModel @Inject constructor(drillRepository: DrillRepository) : ViewModel() {

    val uiState: StateFlow<DrillsUiState> = drillRepository.observeAll()
        .map { DrillsUiState.Ready(groupByLevel(it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DrillsUiState.Loading)
}

/** Beginner to Advanced, then drills with no level. By name within a group. Empty groups are left out. */
fun groupByLevel(drills: List<Drill>): List<DrillGroup> {
    val byLevel = drills.groupBy { it.level }
    return (Level.entries + null).mapNotNull { level ->
        byLevel[level]?.let { DrillGroup(level, it.sortedBy { drill -> drill.name.lowercase() }) }
    }
}
