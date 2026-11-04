package com.vyvyan.badminton.ui.calendar

import com.vyvyan.badminton.domain.CopyWeekUseCase
import com.vyvyan.badminton.domain.model.DayPlan
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.PlannedDrill
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.testing.FakeDrillRepository
import com.vyvyan.badminton.testing.FakePlanRepository
import com.vyvyan.badminton.testing.FakeTraineeRepository
import com.vyvyan.badminton.testing.FakeTrainingRepository
import com.vyvyan.badminton.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.temporal.WeekFields
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 11, 10)
    private val clock = Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val vivian = Trainee(1, "Vivian", avatarKey = "eevee", createdAt = Instant.EPOCH)
    private val an = Trainee(2, "An", avatarKey = "raichu", createdAt = Instant.EPOCH)

    private fun drill(date: LocalDate, position: Int, name: String) =
        PlannedDrill(position.toLong(), date, 1, name, DrillCategory.Clear, position)

    private fun viewModel(plans: FakePlanRepository = FakePlanRepository(), trainees: FakeTraineeRepository = FakeTraineeRepository()) =
        CalendarViewModel(plans, trainees, CopyWeekUseCase(plans, FakeDrillRepository(), FakeTrainingRepository(), clock), clock)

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
        val vm = viewModel(plans, FakeTraineeRepository(listOf(vivian)))

        val state = vm.uiState.first { it.days.isNotEmpty() }

        assertEquals(YearMonth.of(2026, 11), state.month)
        assertEquals(today, state.today)
        assertEquals(setOf(today), state.days.keys)
        assertEquals(listOf("eevee"), state.days.getValue(today).traineeAvatarKeys)
    }

    @Test
    fun `month navigation moves and today returns`() = runTest {
        val vm = viewModel()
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

    @Test
    fun `copying to an empty week needs no confirmation and reports the days`() = runTest {
        val plans = FakePlanRepository()
        val vm = viewModel(plans)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        plans.days[today] = DayPlan(today, assignedTraineeIds = setOf(1))

        vm.startCopyWeek()
        val step = vm.uiState.value.copyWeek as CopyWeekStep.ChooseWeek
        vm.chooseCopyWeek(step.nextWeek)

        assertNull(vm.uiState.value.copyWeek)
        assertEquals(1, vm.uiState.value.weekCopied?.days)
        assertEquals(setOf(1L), plans.days[today.plusWeeks(1)]?.assignedTraineeIds)

        vm.weekCopiedShown()
        assertNull(vm.uiState.value.weekCopied)
    }

    @Test
    fun `this week and next week follow the week's first day`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.startCopyWeek()

        val step = vm.uiState.value.copyWeek as CopyWeekStep.ChooseWeek
        val firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        assertEquals(firstDay, step.thisWeek.weekStart.dayOfWeek)
        assertFalse(step.thisWeek.weekStart.isAfter(today))
        assertTrue(step.thisWeek.weekStart.plusDays(7).isAfter(today))
        assertEquals(step.thisWeek.weekStart.plusWeeks(1), step.nextWeek.weekStart)
        assertFalse(step.nextWeek.hasSomethingToCopy)
    }

    @Test
    fun `a week with plans asks first, and nothing changes until the coach answers`() = runTest {
        val plans = FakePlanRepository()
        val vm = viewModel(plans)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        val kept = DayPlan(today.plusWeeks(1), assignedTraineeIds = setOf(2))
        plans.days[today] = DayPlan(today, assignedTraineeIds = setOf(1))
        plans.days[today.plusWeeks(1)] = kept

        vm.startCopyWeek()
        vm.chooseCopyWeek((vm.uiState.value.copyWeek as CopyWeekStep.ChooseWeek).nextWeek)

        val confirm = vm.uiState.value.copyWeek as CopyWeekStep.ConfirmReplace
        assertEquals(kept, plans.days[today.plusWeeks(1)])

        vm.cancelCopyWeek()
        assertNull(vm.uiState.value.copyWeek)
        assertEquals(kept, plans.days[today.plusWeeks(1)])

        vm.finishCopyWeek(confirm.preview.weekStart, replacePlannedDays = true)
        assertEquals(setOf(1L), plans.days[today.plusWeeks(1)]?.assignedTraineeIds)
    }
}
