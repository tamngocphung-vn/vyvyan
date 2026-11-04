package com.vyvyan.badminton.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.CopyWeekUseCase
import com.vyvyan.badminton.domain.WeekCopyPreview
import com.vyvyan.badminton.domain.model.DayPlan
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.domain.repository.PlanRepository
import com.vyvyan.badminton.domain.repository.TraineeRepository
import com.vyvyan.badminton.ui.components.monthGridDates
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale
import javax.inject.Inject

/** What one calendar cell shows. Lists are complete; the cell decides how many fit. */
data class CalendarDay(
    val date: LocalDate,
    val drillNames: List<String> = emptyList(),
    val traineeAvatarKeys: List<String> = emptyList(),
)

data class CalendarUiState(
    val month: YearMonth,
    val today: LocalDate,
    val firstDayOfWeek: DayOfWeek,
    /** Only days with something planned; other days are blank. */
    val days: Map<LocalDate, CalendarDay> = emptyMap(),
    val copyWeek: CopyWeekStep? = null,
    /** Set after a copy, until the screen has told the coach. */
    val weekCopied: WeekCopied? = null,
)

/** Where the coach is in copying a week's plan. */
sealed interface CopyWeekStep {
    data class ChooseWeek(val thisWeek: WeekCopyPreview, val nextWeek: WeekCopyPreview) : CopyWeekStep

    /** The chosen week already has plans on some days. */
    data class ConfirmReplace(val preview: WeekCopyPreview) : CopyWeekStep
}

data class WeekCopied(val weekStart: LocalDate, val days: Int)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarViewModel @Inject constructor(
    planRepository: PlanRepository,
    traineeRepository: TraineeRepository,
    private val copyWeek: CopyWeekUseCase,
    private val clock: Clock,
) : ViewModel() {

    private val firstDayOfWeek: DayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    private val month = MutableStateFlow(YearMonth.now(clock))
    private val copyStep = MutableStateFlow<CopyWeekStep?>(null)
    private val weekCopied = MutableStateFlow<WeekCopied?>(null)

    val uiState: StateFlow<CalendarUiState> = month
        .flatMapLatest { month ->
            val weeks = monthGridDates(month, firstDayOfWeek)
            combine(
                planRepository.observeRange(weeks.first().first(), weeks.last().last()),
                traineeRepository.observeAll(),
                copyStep,
                weekCopied,
            ) { plans, trainees, copyStep, weekCopied ->
                CalendarUiState(month, LocalDate.now(clock), firstDayOfWeek, calendarDays(plans, trainees), copyStep, weekCopied)
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            CalendarUiState(month.value, LocalDate.now(clock), firstDayOfWeek),
        )

    fun showPreviousMonth() = month.update { it.minusMonths(1) }
    fun showNextMonth() = month.update { it.plusMonths(1) }
    fun showToday() { month.value = YearMonth.now(clock) }

    fun startCopyWeek() {
        val thisWeek = LocalDate.now(clock).with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
        viewModelScope.launch {
            copyStep.value = CopyWeekStep.ChooseWeek(copyWeek.preview(thisWeek), copyWeek.preview(thisWeek.plusWeeks(1)))
        }
    }

    /** Asks first only if the week already has plans that copying would replace. */
    fun chooseCopyWeek(preview: WeekCopyPreview) {
        if (preview.plannedDays > 0) {
            copyStep.value = CopyWeekStep.ConfirmReplace(preview)
        } else {
            finishCopyWeek(preview.weekStart, replacePlannedDays = false)
        }
    }

    fun finishCopyWeek(weekStart: LocalDate, replacePlannedDays: Boolean) {
        copyStep.value = null
        viewModelScope.launch { weekCopied.value = WeekCopied(weekStart, copyWeek.copy(weekStart, replacePlannedDays)) }
    }

    fun cancelCopyWeek() { copyStep.value = null }
    fun weekCopiedShown() { weekCopied.value = null }
}

/** Turns day plans into cells. Trainee avatars follow the trainee list's order (by name). */
fun calendarDays(plans: Map<LocalDate, DayPlan>, trainees: List<Trainee>): Map<LocalDate, CalendarDay> =
    plans.mapValues { (date, plan) ->
        CalendarDay(
            date = date,
            drillNames = plan.drills.sortedBy { it.position }.map { it.drillName },
            traineeAvatarKeys = trainees.filter { it.id in plan.assignedTraineeIds }.map { it.avatarKey },
        )
    }
