package com.vyvyan.badminton.ui.calendar

import com.vyvyan.badminton.domain.model.DayPlan
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.PlannedDrill
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.testing.FakePlanRepository
import com.vyvyan.badminton.testing.FakeTraineeRepository
import com.vyvyan.badminton.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 11, 10)
    private val clock = Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val vivian = Trainee(1, "Vivian", avatarKey = "eevee", createdAt = Instant.EPOCH)
    private val an = Trainee(2, "An", avatarKey = "raichu", createdAt = Instant.EPOCH)

    private fun drill(date: LocalDate, position: Int, name: String) =
        PlannedDrill(position.toLong(), date, 1, name, DrillCategory.Clear, position)

    @Test
    fun `days list drills in day order and avatars in trainee order`() {
        val plans = mapOf(
            today to DayPlan(today, listOf(drill(today, 1, "Smash"), drill(today, 0, "Clear")), setOf(1, 2)),
        )

        val day = calendarDays(plans, listOf(an, vivian)).getValue(today)

        assertEquals(listOf("Clear", "Smash"), day.drillNames)
        assertEquals(listOf("raichu", "eevee"), day.traineeAvatarKeys)
    }

    @Test
    fun `starts on the current month and includes this month's plans`() = runTest {
        val plans = FakePlanRepository()
        plans.days[today] = DayPlan(today, listOf(drill(today, 0, "Drive")), setOf(1))
        plans.days[today.plusMonths(2)] = DayPlan(today.plusMonths(2), listOf(drill(today.plusMonths(2), 0, "Far away")))
        val vm = CalendarViewModel(plans, FakeTraineeRepository(listOf(vivian)), clock)

        val state = vm.uiState.first { it.days.isNotEmpty() }

        assertEquals(YearMonth.of(2026, 11), state.month)
        assertEquals(today, state.today)
        assertEquals(setOf(today), state.days.keys)
        assertEquals(listOf("eevee"), state.days.getValue(today).traineeAvatarKeys)
    }

    @Test
    fun `month navigation moves and today returns`() = runTest {
        val vm = CalendarViewModel(FakePlanRepository(), FakeTraineeRepository(), clock)
        // uiState is WhileSubscribed, so keep a collector running while poking the ViewModel.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.showNextMonth()
        vm.showNextMonth()
        assertEquals(YearMonth.of(2027, 1), vm.uiState.value.month)

        vm.showPreviousMonth()
        assertEquals(YearMonth.of(2026, 12), vm.uiState.value.month)

        vm.showToday()
        assertEquals(YearMonth.of(2026, 11), vm.uiState.value.month)
    }
}
