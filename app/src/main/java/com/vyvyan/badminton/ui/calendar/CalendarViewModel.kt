package com.vyvyan.badminton.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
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
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarViewModel @Inject constructor(
    planRepository: PlanRepository,
    traineeRepository: TraineeRepository,
    private val clock: Clock,
) : ViewModel() {

    private val firstDayOfWeek: DayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    private val month = MutableStateFlow(YearMonth.now(clock))

    val uiState: StateFlow<CalendarUiState> = month
        .flatMapLatest { month ->
            val weeks = monthGridDates(month, firstDayOfWeek)
            combine(
                planRepository.observeRange(weeks.first().first(), weeks.last().last()),
                traineeRepository.observeAll(),
            ) { plans, trainees ->
                CalendarUiState(month, LocalDate.now(clock), firstDayOfWeek, calendarDays(plans, trainees))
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
