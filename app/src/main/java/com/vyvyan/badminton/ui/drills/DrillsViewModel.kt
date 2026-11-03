package com.vyvyan.badminton.ui.drills

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.repository.DrillRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class DrillGroup(val category: DrillCategory, val drills: List<Drill>)

sealed interface DrillsUiState {
    data object Loading : DrillsUiState
    data class Ready(val groups: List<DrillGroup>) : DrillsUiState
}

@HiltViewModel
class DrillsViewModel @Inject constructor(drillRepository: DrillRepository) : ViewModel() {

    val uiState: StateFlow<DrillsUiState> = drillRepository.observeAll()
        .map { DrillsUiState.Ready(groupByCategory(it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DrillsUiState.Loading)
}

/** Groups in [DrillCategory] declaration order, drills by name within a group. Empty groups are left out. */
fun groupByCategory(drills: List<Drill>): List<DrillGroup> {
    val byCategory = drills.groupBy { it.category }
    return DrillCategory.entries.mapNotNull { category ->
        byCategory[category]?.let { DrillGroup(category, it.sortedBy { drill -> drill.name.lowercase() }) }
    }
}
