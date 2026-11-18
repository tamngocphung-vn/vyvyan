package com.vyvyan.badminton.ui.clips

import androidx.lifecycle.SavedStateHandle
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
class ClipViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val day = LocalDate.of(2026, 11, 7)

    private fun clip(id: Long, shot: ClipShot = ClipShot.Smash, date: LocalDate = day, hitMs: Long? = null) =
        Clip(id, shot, date, 10_000, 100, hitMs, "file$id")

    private fun TestScope.viewer(repository: FakeClipRepository, id: Long = 1): ClipViewModel {
        val vm = ClipViewModel(SavedStateHandle(mapOf(ClipViewModel.CLIP_ID_ARG to id)), repository)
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
    fun `deleting closes the screen`() = runTest {
        val vm = viewer(FakeClipRepository(listOf(clip(1))))

        vm.delete()

        assertTrue(vm.uiState.value.isGone)
    }
}
