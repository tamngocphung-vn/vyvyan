package com.vyvyan.badminton.ui.day

import androidx.lifecycle.SavedStateHandle
import com.vyvyan.badminton.domain.SetAttendanceUseCase
import com.vyvyan.badminton.domain.model.Attendance
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.testing.FakeDrillRepository
import com.vyvyan.badminton.testing.FakePlanRepository
import com.vyvyan.badminton.testing.FakeTraineeRepository
import com.vyvyan.badminton.testing.FakeTrainingRepository
import com.vyvyan.badminton.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class DayViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 11, 10)
    private val clock = Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

    private val clear = Drill(1, "Clear", DrillCategory.Clear, 10, null)
    private val smash = Drill(2, "Smash", DrillCategory.Smash, 15, 20)
    private val drive = Drill(3, "Drive", DrillCategory.Drive)
    private val vivian = Trainee(1, "Vivian", avatarKey = "eevee", createdAt = Instant.EPOCH)
    private val an = Trainee(2, "An", avatarKey = "raichu", createdAt = Instant.EPOCH)

    private val plans = FakePlanRepository(library = listOf(clear, smash, drive))
    private val training = FakeTrainingRepository()

    private fun TestScope.viewModel(date: LocalDate = today): DayViewModel {
        val vm = DayViewModel(
            SavedStateHandle(mapOf(DayViewModel.EPOCH_DAY_ARG to date.toEpochDay())),
            plans,
            FakeDrillRepository(listOf(clear, smash, drive)),
            FakeTraineeRepository(listOf(vivian, an)),
            training,
            SetAttendanceUseCase(plans, training, clock),
            clock,
        )
        // uiState is WhileSubscribed: keep a collector running.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    @Test
    fun `added drills use library defaults and keep their order`() = runTest {
        val vm = viewModel()

        vm.addDrill(smash)
        vm.addDrill(clear)

        val drills = vm.uiState.value.drills
        assertEquals(listOf("Smash", "Clear"), drills.map { it.drillName })
        assertEquals(15, drills[0].durationMin)
        assertEquals(20, drills[0].reps)
    }

    @Test
    fun `moving drills swaps neighbours and ignores the edges`() = runTest {
        val vm = viewModel()
        listOf(clear, smash, drive).forEach { vm.addDrill(it) }
        val ids = vm.uiState.value.drills.map { it.id }

        vm.moveDrill(ids[2], up = true)
        assertEquals(listOf("Clear", "Drive", "Smash"), vm.uiState.value.drills.map { it.drillName })

        vm.moveDrill(ids[0], up = true) // already first
        vm.moveDrill(ids[1], up = false) // Smash is last now
        assertEquals(listOf("Clear", "Drive", "Smash"), vm.uiState.value.drills.map { it.drillName })
    }

    @Test
    fun `dropping a dragged drill saves the new order`() = runTest {
        val vm = viewModel()
        listOf(clear, smash, drive).forEach { vm.addDrill(it) }
        val ids = vm.uiState.value.drills.map { it.id }

        vm.reorderDrills(ids.moved(from = 0, to = 2))

        val drills = vm.uiState.value.drills
        assertEquals(listOf("Smash", "Drive", "Clear"), drills.map { it.drillName })
        assertEquals(listOf(0, 1, 2), drills.map { it.position })
    }

    @Test
    fun `moved shifts the elements in between`() {
        val list = listOf("a", "b", "c", "d")

        assertEquals(listOf("b", "c", "a", "d"), list.moved(from = 0, to = 2))
        assertEquals(listOf("d", "a", "b", "c"), list.moved(from = 3, to = 0))
        assertEquals(list, list.moved(from = 1, to = 1))
    }

    @Test
    fun `editing and removing a planned drill`() = runTest {
        val vm = viewModel()
        vm.addDrill(clear)
        val id = vm.uiState.value.drills.single().id

        vm.updateDrill(id, minutes = 25, reps = null, notes = "  Deep to the back line ")
        val updated = vm.uiState.value.drills.single()
        assertEquals(25, updated.durationMin)
        assertEquals("Deep to the back line", updated.notes)

        vm.removeDrill(id)
        assertTrue(vm.uiState.value.drills.isEmpty())
    }

    @Test
    fun `assigned trainees show their attendance`() = runTest {
        val vm = viewModel()
        vm.setAssigned(vivian.id, true)
        vm.setAssigned(an.id, true)

        vm.setAttendance(vivian.id, Attendance.Trained)
        vm.setAttendance(an.id, Attendance.Excused)

        val state = vm.uiState.value
        assertTrue(state.canMarkAttendance)
        assertTrue(state.isToday)
        assertTrue(state.isThisYear)
        assertEquals(
            listOf("An" to Attendance.Excused, "Vivian" to Attendance.Trained), // trainee list order (by name)
            state.assigned.map { it.trainee.name to it.attendance },
        )

        vm.setAttendance(vivian.id, Attendance.Unmarked)
        assertEquals(Attendance.Unmarked, vm.uiState.value.assigned.first { it.trainee.id == vivian.id }.attendance)
    }

    @Test
    fun `future day cannot be marked`() = runTest {
        val tomorrow = today.plusDays(1)
        val vm = viewModel(tomorrow)
        vm.setAssigned(vivian.id, true)

        vm.setAttendance(vivian.id, Attendance.Trained)

        assertFalse(vm.uiState.value.canMarkAttendance)
        assertFalse(vm.uiState.value.isToday)
        assertEquals(Attendance.Unmarked, vm.uiState.value.assigned.single().attendance)
        assertTrue(training.records.isEmpty())
    }

    @Test
    fun `unassigning removes the trainee`() = runTest {
        val vm = viewModel()
        vm.setAssigned(vivian.id, true)
        vm.setAssigned(vivian.id, false)

        assertTrue(vm.uiState.value.assigned.isEmpty())
        assertEquals(2, vm.uiState.value.allTrainees.size)
    }
}
