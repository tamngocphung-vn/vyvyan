package com.vyvyan.badminton.ui.trainees

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.StreakCalculator
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.domain.model.TrainingRecord
import com.vyvyan.badminton.domain.repository.PlanRepository
import com.vyvyan.badminton.domain.repository.TraineeRepository
import com.vyvyan.badminton.domain.repository.TrainingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class TraineeListItem(val trainee: Trainee, val currentStreak: Int)

/** What the quick view shows when a trainee is tapped. [lastSession] is null before their first session. */
data class TraineeQuickView(val trainee: Trainee, val lastSession: TrainingRecord?, val today: LocalDate)

sealed interface TraineesUiState {
    data object Loading : TraineesUiState
    data class Ready(val items: List<TraineeListItem>) : TraineesUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TraineesViewModel @Inject constructor(
    traineeRepository: TraineeRepository,
    planRepository: PlanRepository,
    trainingRepository: TrainingRepository,
    clock: Clock,
) : ViewModel() {

    private val quickViewId = MutableStateFlow<Long?>(null)

    /** The tapped trainee, or null when no quick view is open. A trainee deleted meanwhile closes it. */
    val quickView: StateFlow<TraineeQuickView?> = quickViewId
        .flatMapLatest { id ->
            if (id == null) {
                flowOf(null)
            } else {
                combine(traineeRepository.observe(id), trainingRepository.observeRecords(id)) { trainee, records ->
                    trainee?.let { TraineeQuickView(it, records.maxByOrNull { record -> record.date }, LocalDate.now(clock)) }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun showQuickView(traineeId: Long) {
        quickViewId.value = traineeId
    }

    fun closeQuickView() {
        quickViewId.value = null
    }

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
