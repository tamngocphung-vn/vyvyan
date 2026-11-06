package com.vyvyan.badminton.ui.day

import androidx.lifecycle.SavedStateHandle
import com.vyvyan.badminton.domain.Badge
import com.vyvyan.badminton.domain.SetAttendanceUseCase
import com.vyvyan.badminton.domain.model.RecordDrill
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
import org.junit.Assert.assertNull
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

    private suspend fun planMinutes(date: LocalDate, minutes: Int, vararg trainees: Trainee) {
        plans.addDrill(date, clear.id, minutes, null, null)
        trainees.forEach { plans.assign(it.id, date) }
    }

    @Test
    fun `a first session celebrates First Serve and a repeat tick doesn't`() = runTest {
        planMinutes(today, 30, vivian)
        val vm = viewModel()

        vm.setAttendance(vivian.id, Attendance.Trained)
        assertEquals(BadgeCelebration("Vivian", Badge.FirstServe), vm.uiState.value.celebration)

        vm.celebrationShown()
        assertNull(vm.uiState.value.celebration)

        vm.setAttendance(vivian.id, Attendance.Trained)
        assertNull(vm.uiState.value.celebration)
    }

    @Test
    fun `a session that doesn't reach a badge celebrates nothing`() = runTest {
        planMinutes(today.minusDays(1), 60, vivian)
        planMinutes(today, 60, vivian)
        val yesterday = viewModel(today.minusDays(1))
        yesterday.setAttendance(vivian.id, Attendance.Trained)
        yesterday.celebrationShown()

        val vm = viewModel()
        vm.setAttendance(vivian.id, Attendance.Trained)

        assertNull(vm.uiState.value.celebration)
    }

    @Test
    fun `a session that reaches the hours celebrates that badge`() = runTest {
        training.saveRecord(vivian.id, today.minusDays(1), Instant.EPOCH, listOf(RecordDrill("Clear", DrillCategory.Clear, 19 * 60)))
        planMinutes(today, 60, vivian)
        val vm = viewModel()

        vm.setAttendance(vivian.id, Attendance.Trained)

        assertEquals(BadgeCelebration("Vivian", Badge.CourtExplorer), vm.uiState.value.celebration)
    }

    @Test
    fun `badges earned together come one at a time, in order`() = runTest {
        planMinutes(today, 20 * 60, vivian)
        val vm = viewModel()

        vm.setAttendance(vivian.id, Attendance.Trained)
        assertEquals(Badge.FirstServe, vm.uiState.value.celebration?.badge)

        vm.celebrationShown()
        assertEquals(Badge.CourtExplorer, vm.uiState.value.celebration?.badge)

        vm.celebrationShown()
        assertNull(vm.uiState.value.celebration)
    }

    @Test
    fun `excused, unmarked and future days celebrate nothing`() = runTest {
        planMinutes(today, 30, vivian)
        planMinutes(today.plusDays(1), 30, vivian)
        val vm = viewModel()

        vm.setAttendance(vivian.id, Attendance.Excused)
        assertNull(vm.uiState.value.celebration)
        vm.setAttendance(vivian.id, Attendance.Unmarked)
        assertNull(vm.uiState.value.celebration)

        val future = viewModel(today.plusDays(1))
        future.setAttendance(vivian.id, Attendance.Trained)
        assertNull(future.uiState.value.celebration)
    }

    @Test
    fun `each trainee gets their own celebration`() = runTest {
        planMinutes(today, 30, vivian, an)
        val vm = viewModel()

        vm.setAttendance(vivian.id, Attendance.Trained)
        vm.setAttendance(an.id, Attendance.Trained)

        assertEquals("Vivian", vm.uiState.value.celebration?.traineeName)
        vm.celebrationShown()
        assertEquals("An", vm.uiState.value.celebration?.traineeName)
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
