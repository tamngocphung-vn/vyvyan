package com.vyvyan.badminton.ui.technique

import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.testing.FakeClipRepository
import com.vyvyan.badminton.testing.FakeTraineeRepository
import com.vyvyan.badminton.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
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
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class TechniqueViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 11, 7)
    private val clock = Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val vivian = Trainee(1, "Vivian", avatarKey = "eevee", createdAt = Instant.EPOCH)
    private val an = Trainee(2, "An", avatarKey = "raichu", createdAt = Instant.EPOCH)
    private val trainees = FakeTraineeRepository(listOf(vivian, an))

    private fun clip(id: Long, traineeId: Long, shot: ClipShot = ClipShot.Smash, date: LocalDate = today) =
        Clip(id, traineeId, shot, date, 10_000, 1_000_000, null, "file$id")

    private fun TestScope.viewModel(clips: FakeClipRepository): TechniqueViewModel {
        val vm = TechniqueViewModel(clips, trainees, clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    @Test
    fun `everyone's clips show together, newest first, with their trainee`() = runTest {
        val vm = viewModel(FakeClipRepository(listOf(clip(1, vivian.id, date = today.minusDays(5)), clip(2, an.id))))

        val state = vm.uiState.value

        assertEquals(listOf(2L, 1L), state.clips.map { it.clip.id })
        assertEquals(listOf("An", "Vivian"), state.clips.map { it.trainee.name })
        assertEquals(2, state.clipCount)
        assertEquals(2_000_000L, state.totalBytes)
    }

    @Test
    fun `filters narrow the list, and tapping the same one again clears it`() = runTest {
        val vm = viewModel(
            FakeClipRepository(listOf(clip(1, vivian.id, ClipShot.Smash), clip(2, vivian.id, ClipShot.Clear), clip(3, an.id, ClipShot.Smash))),
        )

        vm.filterByTrainee(vivian.id)
        assertEquals(setOf(1L, 2L), vm.uiState.value.clips.map { it.clip.id }.toSet())

        vm.filterByShot(ClipShot.Smash)
        assertEquals(listOf(1L), vm.uiState.value.clips.map { it.clip.id })
        assertEquals(3, vm.uiState.value.clipCount) // the storage line still counts every clip

        vm.filterByTrainee(vivian.id)
        assertNull(vm.uiState.value.traineeFilter)
        assertEquals(setOf(1L, 3L), vm.uiState.value.clips.map { it.clip.id }.toSet())

        vm.filterByShot(null)
        assertEquals(3, vm.uiState.value.clips.size)
    }

    @Test
    fun `a picked video is added to the chosen trainee`() = runTest {
        val clips = FakeClipRepository()
        val vm = viewModel(clips)

        vm.clipPicked("content://video")
        assertEquals("content://video", vm.uiState.value.clipToAdd)

        vm.addClip(an.id, ClipShot.StickSmash, today.minusDays(2))

        val added = vm.uiState.value.clips.single()
        assertEquals(an.id, added.clip.traineeId)
        assertEquals(ClipShot.StickSmash, added.clip.shot)
        assertEquals(today.minusDays(2), added.clip.recordedOn)
        assertNull(vm.uiState.value.clipToAdd)
        assertFalse(vm.uiState.value.addFailed)
    }

    @Test
    fun `cancelling adds nothing`() = runTest {
        val vm = viewModel(FakeClipRepository())

        vm.clipPicked("content://video")
        vm.cancelAdd()

        assertNull(vm.uiState.value.clipToAdd)
        assertTrue(vm.uiState.value.clips.isEmpty())
    }

    @Test
    fun `a video that can't be read says so, until the next one is picked`() = runTest {
        val clips = FakeClipRepository().apply { addSucceeds = false }
        val vm = viewModel(clips)

        vm.clipPicked("content://broken")
        vm.addClip(vivian.id, ClipShot.Smash, today)
        assertTrue(vm.uiState.value.addFailed)

        vm.clipPicked("content://other")
        assertFalse(vm.uiState.value.addFailed)
    }

    @Test
    fun `a filter for a trainee who was deleted is dropped`() = runTest {
        val vm = viewModel(FakeClipRepository(listOf(clip(1, vivian.id), clip(2, an.id))))
        vm.filterByTrainee(an.id)

        trainees.delete(an.id)

        assertNull(vm.uiState.value.traineeFilter)
        assertEquals(listOf(1L), vm.uiState.value.clips.map { it.clip.id })
    }
}
