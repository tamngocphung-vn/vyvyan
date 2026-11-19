package com.vyvyan.badminton.ui.clips

import androidx.lifecycle.SavedStateHandle
import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.model.VideoPoint
import com.vyvyan.badminton.domain.model.Sketch
import com.vyvyan.badminton.domain.model.ClipDrawing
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

    @Test
    fun `marks on the same frame build one drawing and undo takes the last off`() = runTest {
        val repository = FakeClipRepository(listOf(clip(1)))
        val vm = viewer(repository)
        val arrow = Sketch.Arrow(VideoPoint(0.1f, 0.1f), VideoPoint(0.5f, 0.5f))
        val angle = Sketch.Angle(VideoPoint(0.2f, 0.2f), VideoPoint(0.3f, 0.4f), VideoPoint(0.5f, 0.3f))

        vm.addSketch(1_000, 16, arrow)
        vm.addSketch(1_010, 16, angle) // same frame, a slightly different pause
        vm.addSketch(2_000, 16, arrow)

        assertEquals(
            listOf(ClipDrawing(1_000, listOf(arrow, angle)), ClipDrawing(2_000, listOf(arrow))),
            vm.uiState.value.drawings,
        )

        vm.undoSketch(1_005, 16)
        assertEquals(listOf(arrow), vm.uiState.value.drawings.first().sketches)
    }

    @Test
    fun `a dragged angle point replaces the angle and clearing removes the moment`() = runTest {
        val repository = FakeClipRepository(listOf(clip(1)))
        val vm = viewer(repository)
        val angle = Sketch.Angle(VideoPoint(0.2f, 0.2f), VideoPoint(0.3f, 0.4f), VideoPoint(0.5f, 0.3f))
        vm.addSketch(1_000, 16, angle)

        val moved = angle.copy(joint = VideoPoint(0.35f, 0.45f))
        vm.replaceSketch(1_000, 16, 0, moved)
        assertEquals(listOf(moved), vm.uiState.value.drawings.single().sketches)

        vm.clearDrawing(1_000, 16)
        assertTrue(vm.uiState.value.drawings.isEmpty())
    }
}

