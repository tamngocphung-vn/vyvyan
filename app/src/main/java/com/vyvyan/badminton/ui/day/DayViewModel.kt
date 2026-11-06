package com.vyvyan.badminton.ui.day

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.Badge
import com.vyvyan.badminton.domain.SetAttendanceUseCase
import com.vyvyan.badminton.domain.earnedBadges
import com.vyvyan.badminton.domain.model.Attendance
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.PlannedDrill
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.domain.repository.DrillRepository
import com.vyvyan.badminton.domain.repository.PlanRepository
import com.vyvyan.badminton.domain.repository.TraineeRepository
import com.vyvyan.badminton.domain.repository.TrainingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class AssignedTrainee(val trainee: Trainee, val attendance: Attendance)

/** [traineeName] just earned [badge] by being ticked as Trained. */
data class BadgeCelebration(val traineeName: String, val badge: Badge)

data class DayUiState(
    val date: LocalDate,
    val isToday: Boolean,
    /** The title leaves the year out for this year's dates, so it fits on one line. */
    val isThisYear: Boolean = true,
    /** Trained/Excused can be set only today or on past days. */
    val canMarkAttendance: Boolean,
    val isLoading: Boolean = true,
    val drills: List<PlannedDrill> = emptyList(),
    val assigned: List<AssignedTrainee> = emptyList(),
    /** Everyone, for the assign sheet. */
    val allTrainees: List<Trainee> = emptyList(),
    /** The drill library, for the add-drill sheet. */
    val library: List<Drill> = emptyList(),
    /** The badge to celebrate now. Others wait their turn. */
    val celebration: BadgeCelebration? = null,
)

@HiltViewModel
class DayViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val planRepository: PlanRepository,
    drillRepository: DrillRepository,
    traineeRepository: TraineeRepository,
    private val trainingRepository: TrainingRepository,
    private val setAttendanceUseCase: SetAttendanceUseCase,
    clock: Clock,
) : ViewModel() {

    val date: LocalDate = LocalDate.ofEpochDay(checkNotNull(savedStateHandle.get<Long>(EPOCH_DAY_ARG)))
    private val today = LocalDate.now(clock)
    private val celebrations = MutableStateFlow<List<BadgeCelebration>>(emptyList())

    val uiState: StateFlow<DayUiState> = combine(
        planRepository.observeDay(date),
        traineeRepository.observeAll(),
        trainingRepository.observeTrainedTraineeIds(date),
        drillRepository.observeAll(),
        celebrations,
    ) { day, trainees, trainedIds, library, celebrations ->
        DayUiState(
            date = date,
            isToday = date == today,
            isThisYear = date.year == today.year,
            canMarkAttendance = !date.isAfter(today),
            isLoading = false,
            drills = day.drills.sortedBy { it.position },
            assigned = trainees.filter { it.id in day.assignedTraineeIds }.map { trainee ->
                val attendance = when (trainee.id) {
                    in trainedIds -> Attendance.Trained
                    in day.excusedTraineeIds -> Attendance.Excused
                    else -> Attendance.Unmarked
                }
                AssignedTrainee(trainee, attendance)
            },
            allTrainees = trainees,
            library = library,
            celebration = celebrations.firstOrNull(),
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        DayUiState(date, isToday = date == today, isThisYear = date.year == today.year, canMarkAttendance = !date.isAfter(today)),
    )

    /** Appends [drill] to the day with the library's default minutes and reps. */
    fun addDrill(drill: Drill) = viewModelScope.launch {
        planRepository.addDrill(date, drill.id, drill.defaultDurationMin, drill.defaultReps, notes = null)
    }

    fun updateDrill(plannedDrillId: Long, minutes: Int?, reps: Int?, notes: String?) = viewModelScope.launch {
        planRepository.updateDrill(plannedDrillId, minutes, reps, notes?.trim()?.ifEmpty { null })
    }

    fun removeDrill(plannedDrillId: Long) = viewModelScope.launch { planRepository.removeDrill(plannedDrillId) }

    /** For screen readers, which can't drag. Moving the first up or the last down does nothing. */
    fun moveDrill(plannedDrillId: Long, up: Boolean) {
        val ids = uiState.value.drills.map { it.id }.toMutableList()
        val from = ids.indexOf(plannedDrillId)
        val to = if (up) from - 1 else from + 1
        if (from < 0 || to !in ids.indices) return
        ids[from] = ids[to].also { ids[to] = ids[from] }
        viewModelScope.launch { planRepository.reorderDrills(date, ids) }
    }

    /** The drop of a drag. Dropping a drill back where it started writes nothing. */
    fun reorderDrills(orderedIds: List<Long>) {
        if (orderedIds == uiState.value.drills.map { it.id }) return
        viewModelScope.launch { planRepository.reorderDrills(date, orderedIds) }
    }

    fun setAssigned(traineeId: Long, assigned: Boolean) = viewModelScope.launch {
        if (assigned) planRepository.assign(traineeId, date) else planRepository.unassign(traineeId, date)
    }

    fun setAttendance(traineeId: Long, attendance: Attendance) = viewModelScope.launch {
        val before = earnedBadgesOf(traineeId)
        setAttendanceUseCase(traineeId, date, attendance)
        val newBadges = earnedBadgesOf(traineeId) - before
        val name = uiState.value.allTrainees.firstOrNull { it.id == traineeId }?.name ?: return@launch
        celebrations.update { queue -> queue + newBadges.map { BadgeCelebration(name, it) } }
    }

    private suspend fun earnedBadgesOf(traineeId: Long): Set<Badge> =
        earnedBadges(trainingRepository.observeRecords(traineeId).first()).map { it.badge }.toSet()

    /** Closes the current celebration and moves on to the next, if any. */
    fun celebrationShown() = celebrations.update { it.drop(1) }

    companion object {
        const val EPOCH_DAY_ARG = "epochDay"
    }
}
