package com.vyvyan.badminton.ui.technique

import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.testing.FakeClipRepository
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
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class TechniqueViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 11, 7)
    private val clock = Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

    private fun clip(id: Long, shot: ClipShot = ClipShot.Smash, date: LocalDate = today) =
        Clip(id, shot, date, 10_000, 1_000_000, null, "file$id")

    private fun TestScope.viewModel(clips: FakeClipRepository): TechniqueViewModel {
        val vm = TechniqueViewModel(clips, clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    @Test
    fun `the library shows every clip, newest first`() = runTest {
        val vm = viewModel(FakeClipRepository(listOf(clip(1, date = today.minusDays(5)), clip(2))))

        val state = vm.uiState.value

        assertEquals(listOf(2L, 1L), state.clips.map { it.id })
        assertEquals(2, state.clipCount)
        assertEquals(2_000_000L, state.totalBytes)
    }

    @Test
    fun `the shot filter narrows the list, and tapping it again clears it`() = runTest {
        val vm = viewModel(FakeClipRepository(listOf(clip(1, ClipShot.Smash), clip(2, ClipShot.Clear), clip(3, ClipShot.Smash))))

        vm.filterByShot(ClipShot.Smash)
        assertEquals(setOf(1L, 3L), vm.uiState.value.clips.map { it.id }.toSet())
        assertEquals(3, vm.uiState.value.clipCount) // the storage line still counts every clip

        vm.filterByShot(ClipShot.Smash)
        assertNull(vm.uiState.value.shotFilter)
        assertEquals(3, vm.uiState.value.clips.size)

        vm.filterByShot(ClipShot.Clear)
        vm.filterByShot(null)
        assertEquals(3, vm.uiState.value.clips.size)
    }

    @Test
    fun `a picked video is added with its shot and date`() = runTest {
        val vm = viewModel(FakeClipRepository())

        vm.clipPicked("content://video")
        assertEquals("content://video", vm.uiState.value.clipToAdd)

        vm.addClip(ClipShot.StickSmash, today.minusDays(2))

        val added = vm.uiState.value.clips.single()
        assertEquals(ClipShot.StickSmash, added.shot)
        assertEquals(today.minusDays(2), added.recordedOn)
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
        vm.addClip(ClipShot.Smash, today)
        assertTrue(vm.uiState.value.addFailed)

        vm.clipPicked("content://other")
        assertFalse(vm.uiState.value.addFailed)
    }
}
