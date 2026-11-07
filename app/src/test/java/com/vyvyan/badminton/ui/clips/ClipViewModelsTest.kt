package com.vyvyan.badminton.ui.clips

import androidx.lifecycle.SavedStateHandle
import com.vyvyan.badminton.domain.ClipAlignment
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ClipViewModelsTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val day = LocalDate.of(2026, 11, 7)

    private fun clip(id: Long, shot: ClipShot = ClipShot.Smash, date: LocalDate = day, hitMs: Long? = null, traineeId: Long = 1) =
        Clip(id, traineeId, shot, date, 10_000, 100, hitMs, "file$id")

    private fun TestScope.viewer(repository: FakeClipRepository, id: Long = 1): ClipViewModel {
        val vm = ClipViewModel(SavedStateHandle(mapOf(ClipViewModel.CLIP_ID_ARG to id)), repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    private fun TestScope.compare(repository: FakeClipRepository, first: Long, second: Long): CompareClipsViewModel {
        val vm = CompareClipsViewModel(
            SavedStateHandle(mapOf(CompareClipsViewModel.FIRST_CLIP_ID_ARG to first, CompareClipsViewModel.SECOND_CLIP_ID_ARG to second)),
            repository,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    @Test
    fun `marking the hit saves it and stays inside the clip`() = runTest {
        val repository = FakeClipRepository(listOf(clip(1)))
        val vm = viewer(repository)

        vm.markHit(6_200)
        assertEquals(6_200L, vm.uiState.value.clip?.hitMs)

        vm.markHit(99_000)
        assertEquals(10_000L, vm.uiState.value.clip?.hitMs)
    }

    @Test
    fun `the shot can be corrected`() = runTest {
        val vm = viewer(FakeClipRepository(listOf(clip(1))))

        vm.setShot(ClipShot.Clear)

        assertEquals(ClipShot.Clear, vm.uiState.value.clip?.shot)
    }

    @Test
    fun `other clips are this trainee's, with the same shot first`() = runTest {
        val repository = FakeClipRepository(
            listOf(
                clip(1, ClipShot.Smash),
                clip(2, ClipShot.Clear, day.minusDays(1)),
                clip(3, ClipShot.Smash, day.minusDays(2)),
                clip(4, ClipShot.Smash, traineeId = 2),
            ),
        )

        assertEquals(listOf(3L, 2L), viewer(repository).uiState.value.otherClips.map { it.id })
    }

    @Test
    fun `deleting closes the screen`() = runTest {
        val vm = viewer(FakeClipRepository(listOf(clip(1))))

        vm.delete()

        assertTrue(vm.uiState.value.isGone)
    }

    @Test
    fun `comparing puts the older clip first, whichever was opened`() = runTest {
        val repository = FakeClipRepository(listOf(clip(1, date = day, hitMs = 3_000), clip(2, date = day.minusDays(30), hitMs = 5_000)))

        val state = compare(repository, 1, 2).uiState.value

        assertEquals(2L, state.older?.id)
        assertEquals(1L, state.newer?.id)
        assertEquals(ClipAlignment(beforeHitMs = 3_000, afterHitMs = 5_000), state.alignment)
    }

    @Test
    fun `comparing closes if a clip is deleted`() = runTest {
        val repository = FakeClipRepository(listOf(clip(1, hitMs = 3_000), clip(2, hitMs = 5_000)))
        val vm = compare(repository, 1, 2)

        repository.delete(2)

        assertTrue(vm.uiState.value.isGone)
    }
}
