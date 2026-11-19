package com.vyvyan.badminton.ui.trainees

import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.RecordDrill
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.testing.FakePlanRepository
import com.vyvyan.badminton.testing.FakeTraineeRepository
import com.vyvyan.badminton.testing.FakeTrainingRepository
import com.vyvyan.badminton.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class TraineesViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 11, 10)
    private val clock = Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

    @Test
    fun `each trainee shows their current streak`() = runTest {
        val trainees = FakeTraineeRepository(
            listOf(
                Trainee(1, "Vivian", avatarKey = "eevee", createdAt = Instant.EPOCH),
                Trainee(2, "An", avatarKey = "raichu", createdAt = Instant.EPOCH),
            ),
        )
        val plans = FakePlanRepository()
        val training = FakeTrainingRepository()
        // Vivian: trained on both past sessions. An: missed the last one.
        listOf(today.minusDays(5), today.minusDays(2)).forEach { day ->
            plans.assign(1, day)
            plans.assign(2, day)
            training.saveRecord(1, day, Instant.EPOCH, emptyList())
        }
        training.saveRecord(2, today.minusDays(5), Instant.EPOCH, emptyList())

        val ready = TraineesViewModel(trainees, plans, training, clock).uiState
            .filterIsInstance<TraineesUiState.Ready>().first()

        assertEquals(listOf("An" to 0, "Vivian" to 2), ready.items.map { it.trainee.name to it.currentStreak })
    }

    @Test
    fun `tapping a trainee shows their note and newest session, and closing hides it`() = runTest {
        val vivian = Trainee(1, "Vivian", avatarKey = "eevee", createdAt = Instant.EPOCH, coachNote = "Earlier preparation")
        val trainees = FakeTraineeRepository(listOf(vivian))
        val training = FakeTrainingRepository()
        training.saveRecord(1, today.minusDays(9), Instant.EPOCH, listOf(RecordDrill("Drive", DrillCategory.Drive, 15)))
        training.saveRecord(1, today.minusDays(2), Instant.EPOCH, listOf(RecordDrill("Clear", DrillCategory.Clear, 10)))
        val vm = TraineesViewModel(trainees, FakePlanRepository(), training, clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.quickView.collect {} }

        assertNull(vm.quickView.value)
        vm.showQuickView(1)

        val view = vm.quickView.value
        assertEquals("Earlier preparation", view?.trainee?.coachNote)
        assertEquals(today.minusDays(2), view?.lastSession?.date)
        assertEquals(listOf("Clear"), view?.lastSession?.drills?.map { it.drillName })

        vm.closeQuickView()
        assertNull(vm.quickView.value)
    }

    @Test
    fun `a trainee without sessions has no last session, and deleting them closes the quick view`() = runTest {
        val trainees = FakeTraineeRepository(listOf(Trainee(2, "An", avatarKey = "raichu", createdAt = Instant.EPOCH)))
        val vm = TraineesViewModel(trainees, FakePlanRepository(), FakeTrainingRepository(), clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.quickView.collect {} }

        vm.showQuickView(2)
        assertEquals("An", vm.quickView.value?.trainee?.name)
        assertNull(vm.quickView.value?.lastSession)

        trainees.delete(2)
        assertNull(vm.quickView.value)
    }
}
