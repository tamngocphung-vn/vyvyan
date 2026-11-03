package com.vyvyan.badminton.ui.trainees

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.StreakCalculator
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.domain.repository.PlanRepository
import com.vyvyan.badminton.domain.repository.TraineeRepository
import com.vyvyan.badminton.domain.repository.TrainingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class TraineeListItem(val trainee: Trainee, val currentStreak: Int)

sealed interface TraineesUiState {
    data object Loading : TraineesUiState
    data class Ready(val items: List<TraineeListItem>) : TraineesUiState
}

@HiltViewModel
class TraineesViewModel @Inject constructor(
    traineeRepository: TraineeRepository,
    planRepository: PlanRepository,
    trainingRepository: TrainingRepository,
    clock: Clock,
) : ViewModel() {

    val uiState: StateFlow<TraineesUiState> = combine(
        traineeRepository.observeAll(),
        planRepository.observeAssignedDatesByTrainee(),
        planRepository.observeExcusedDatesByTrainee(),
        trainingRepository.observeTrainedDatesByTrainee(),
    ) { trainees, assigned, excused, trained ->
        val today = LocalDate.now(clock)
        TraineesUiState.Ready(
            trainees.map { trainee ->
                val streaks = StreakCalculator.calculate(
                    assigned = assigned[trainee.id].orEmpty(),
                    trained = trained[trainee.id].orEmpty(),
                    today = today,
                    excused = excused[trainee.id].orEmpty(),
                )
                TraineeListItem(trainee, streaks.current)
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TraineesUiState.Loading)
}
