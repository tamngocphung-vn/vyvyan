package com.vyvyan.badminton.ui.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.DayStatus
import com.vyvyan.badminton.domain.EarnedBadge
import com.vyvyan.badminton.domain.StreakCalculator
import com.vyvyan.badminton.domain.Streaks
import com.vyvyan.badminton.domain.TrainingProgress
import com.vyvyan.badminton.domain.dayStatuses
import com.vyvyan.badminton.domain.earnedBadges
import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.domain.trainingProgress
import com.vyvyan.badminton.domain.model.TrainingRecord
import com.vyvyan.badminton.domain.repository.ClipRepository
import com.vyvyan.badminton.domain.repository.PlanRepository
import com.vyvyan.badminton.domain.repository.TraineeRepository
import com.vyvyan.badminton.domain.repository.TrainingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.WeekFields
import java.util.Locale
import javax.inject.Inject

data class ProfileUiState(
    /** The month shown on the streak calendar. The stats don't depend on it. */
    val month: YearMonth,
    val today: LocalDate,
    val firstDayOfWeek: DayOfWeek,
    val isLoading: Boolean = true,
    val trainee: Trainee? = null,
    val streaks: Streaks = Streaks(current = 0, best = 0),
    val totalSessions: Int = 0,
    val badges: List<EarnedBadge> = emptyList(),
    val progress: TrainingProgress = TrainingProgress(),
    /** Each trained day's minutes, for the year grid. */
    val trainedMinutes: Map<LocalDate, Int> = emptyMap(),
    /** Only days the trainee was assigned or trained; other days are blank. */
    val days: Map<LocalDate, DayStatus> = emptyMap(),
    /** The soonest session still to come: today if it isn't marked yet, otherwise a later day. */
    val nextSession: LocalDate? = null,
    /** Completed sessions, newest first. */
    val history: List<TrainingRecord> = emptyList(),
    /** The trainee no longer exists (deleted from the editor): the screen should close. */
    val isGone: Boolean = false,
    /** Newest first. */
    val clips: List<Clip> = emptyList(),
    /** A video has been picked and waits for its shot type and date. */
    val clipToAdd: String? = null,
    val isAddingClip: Boolean = false,
    val clipAddFailed: Boolean = false,
)

private data class ClipAdding(val pickedUri: String? = null, val isAdding: Boolean = false, val failed: Boolean = false)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val traineeRepository: TraineeRepository,
    private val clipRepository: ClipRepository,
    planRepository: PlanRepository,
    trainingRepository: TrainingRepository,
    private val clock: Clock,
) : ViewModel() {

    private val traineeId: Long = checkNotNull(savedStateHandle[TRAINEE_ID_ARG])
    private val firstDayOfWeek: DayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    private val month = MutableStateFlow(YearMonth.now(clock))
    private val clipAdding = MutableStateFlow(ClipAdding())

    val uiState: StateFlow<ProfileUiState> = combine(
        traineeRepository.observe(traineeId),
        planRepository.observeAssignedDates(traineeId),
        planRepository.observeExcusedDatesByTrainee().map { it[traineeId].orEmpty() },
        trainingRepository.observeRecords(traineeId),
        month,
    ) { trainee, assigned, excused, records, month ->
        val today = LocalDate.now(clock)
        val trained = records.map { it.date }
        val days = dayStatuses(assigned, trained, excused, today)
        ProfileUiState(
            month = month,
            today = today,
            firstDayOfWeek = firstDayOfWeek,
            isLoading = false,
            trainee = trainee,
            streaks = StreakCalculator.calculate(assigned, trained, today, excused),
            totalSessions = records.size,
            badges = earnedBadges(records),
            progress = trainingProgress(records),
            trainedMinutes = records.associate { it.date to it.totalMinutes },
            days = days,
            nextSession = days.filterValues { it == DayStatus.Scheduled }.keys.minOrNull(),
            history = records,
            isGone = trainee == null,
        )
    }.combine(combine(clipRepository.observeForTrainee(traineeId), clipAdding, ::Pair)) { state, (clips, adding) ->
        state.copy(clips = clips, clipToAdd = adding.pickedUri, isAddingClip = adding.isAdding, clipAddFailed = adding.failed)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        ProfileUiState(month.value, LocalDate.now(clock), firstDayOfWeek),
    )

    fun showPreviousMonth() = month.update { it.minusMonths(1) }
    fun showNextMonth() = month.update { it.plusMonths(1) }
    fun showToday() { month.value = YearMonth.now(clock) }

    fun setAvatar(key: String) {
        val trainee = uiState.value.trainee ?: return
        viewModelScope.launch { traineeRepository.upsert(trainee.copy(avatarKey = key)) }
    }

    /** A blank note is stored as no note. Does nothing if the text didn't change. */
    fun setCoachNote(text: String) {
        val trainee = uiState.value.trainee ?: return
        val note = text.trim().ifEmpty { null }
        if (note == trainee.coachNote) return
        viewModelScope.launch { traineeRepository.upsert(trainee.copy(coachNote = note)) }
    }

    fun clipPicked(uri: String) = clipAdding.update { it.copy(pickedUri = uri, failed = false) }
    fun cancelAddClip() = clipAdding.update { it.copy(pickedUri = null) }

    fun addClip(shot: ClipShot, recordedOn: LocalDate) {
        val uri = clipAdding.value.pickedUri ?: return
        clipAdding.value = ClipAdding(isAdding = true)
        viewModelScope.launch {
            val added = clipRepository.add(traineeId, uri, shot, recordedOn)
            clipAdding.value = ClipAdding(failed = !added)
        }
    }

    companion object {
        const val TRAINEE_ID_ARG = "traineeId"
    }
}
