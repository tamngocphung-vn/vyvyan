package com.vyvyan.badminton.ui.tactics

import androidx.lifecycle.SavedStateHandle
import com.vyvyan.badminton.domain.Formation
import com.vyvyan.badminton.domain.model.ArrowKind
import com.vyvyan.badminton.domain.model.CourtPoint
import com.vyvyan.badminton.domain.model.TacticMode
import com.vyvyan.badminton.domain.model.TacticPlay
import com.vyvyan.badminton.testing.FakeTacticRepository
import com.vyvyan.badminton.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

class TacticBoardViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val attack = Formation.DoublesAttack.frame()
    private val saved = TacticPlay(7, "Clear → attack", TacticMode.Doubles, listOf(attack, Formation.DoublesDefence.frame()), Instant.EPOCH)

    private fun viewModel(repository: FakeTacticRepository, playId: Long = 0) =
        TacticBoardViewModel(SavedStateHandle(mapOf(TacticBoardViewModel.PLAY_ID_ARG to playId)), repository)

    @Test
    fun aNewPlayStartsInDoublesAtTheServe() {
        val state = viewModel(FakeTacticRepository()).uiState.value
        assertTrue(state.isNew)
        assertEquals(TacticMode.Doubles, state.draft.mode)
        assertEquals(listOf(Formation.DoublesServe.frame()), state.draft.frames)
        assertFalse(state.hasChanges)
    }

    @Test
    fun aSavedPlayOpensWithItsFrames() {
        val state = viewModel(FakeTacticRepository(listOf(saved)), 7).uiState.value
        assertFalse(state.isLoading)
        assertEquals(saved.frames, state.draft.frames)
        assertEquals("Clear → attack", state.draft.name)
    }

    @Test
    fun aMissingPlayCloses() {
        assertTrue(viewModel(FakeTacticRepository(), 99).uiState.value.isDone)
    }

    @Test
    fun movingADotChangesOnlyThatFrame() {
        val vm = viewModel(FakeTacticRepository(listOf(saved)), 7)
        vm.selectFrame(1)
        vm.movePlayer(0, CourtPoint(0.1f, 0.9f))

        val state = vm.uiState.value
        assertEquals(CourtPoint(0.1f, 0.9f), state.draft.frames[1].players[0])
        assertEquals(attack, state.draft.frames[0])
        assertTrue(state.hasChanges)
    }

    @Test
    fun movingBackToTheSavedSpotIsNoChange() {
        val vm = viewModel(FakeTacticRepository(listOf(saved)), 7)
        val original = attack.shuttle
        vm.moveShuttle(CourtPoint(0.2f, 0.2f))
        vm.moveShuttle(original)
        assertFalse(vm.uiState.value.hasChanges)
    }

    @Test
    fun eachDotKeepsOneArrow() {
        val vm = viewModel(FakeTacticRepository())
        val frame = vm.uiState.value.frame
        val a = frame.players[0]
        vm.addArrow(a, CourtPoint(0.5f, 0.6f), ArrowKind.Move) // the move tool draws nothing
        assertTrue(vm.uiState.value.frame.arrows.isEmpty())

        vm.selectTool(BoardTool.Arrow)
        vm.addArrow(frame.shuttle, CourtPoint(0.5f, 0.2f), ArrowKind.Shot)
        vm.addArrow(a, CourtPoint(0.3f, 0.7f), ArrowKind.Move)
        vm.addArrow(a, CourtPoint(0.7f, 0.9f), ArrowKind.Move) // replaces A's first run
        vm.addArrow(frame.players[1], CourtPoint(0.2f, 0.9f), ArrowKind.Move)

        val arrows = vm.uiState.value.frame.arrows
        assertEquals(listOf(ArrowKind.Shot, ArrowKind.Move, ArrowKind.Move), arrows.map { it.kind })
        assertEquals(CourtPoint(0.7f, 0.9f), arrows[1].to)
        vm.removeLastArrow()
        assertEquals(2, vm.uiState.value.frame.arrows.size)
    }

    @Test
    fun aNewFrameGoesAfterTheSelectedOneAndStartsWhereItsArrowsLead() {
        val vm = viewModel(FakeTacticRepository())
        val start = vm.uiState.value.frame.players[0]
        vm.selectTool(BoardTool.Arrow)
        vm.addArrow(start, CourtPoint(0.3f, 0.9f), ArrowKind.Move)
        vm.addFrame()

        val state = vm.uiState.value
        assertEquals(2, state.draft.frames.size)
        assertEquals(1, state.frameIndex)
        assertEquals(CourtPoint(0.3f, 0.9f), state.frame.players[0])
        assertTrue(state.frame.arrows.isEmpty())
    }

    @Test
    fun deletingAFrameSelectsTheOneBefore() {
        val vm = viewModel(FakeTacticRepository(listOf(saved)), 7)
        vm.selectFrame(1)
        vm.deleteFrame()
        assertEquals(listOf(attack), vm.uiState.value.draft.frames)
        assertEquals(0, vm.uiState.value.frameIndex)
        vm.deleteFrame() // the last frame stays
        assertEquals(1, vm.uiState.value.draft.frames.size)
    }

    @Test
    fun aFormationSetsTheDots() {
        val vm = viewModel(FakeTacticRepository())
        vm.selectTool(BoardTool.Arrow)
        vm.addArrow(vm.uiState.value.frame.shuttle, CourtPoint(0.5f, 0.2f), ArrowKind.Shot)
        vm.applyFormation(Formation.DoublesDefence)

        val frame = vm.uiState.value.frame
        assertEquals(Formation.DoublesDefence.frame().players, frame.players)
        assertTrue(frame.arrows.isEmpty())

        vm.movePlayer(0, CourtPoint(0.1f, 0.1f))
        vm.resetFrame()
        assertEquals(Formation.DoublesDefence.frame().players, vm.uiState.value.frame.players)
    }

    @Test
    fun aSinglesFormationDoesNothingInDoubles() {
        val vm = viewModel(FakeTacticRepository())
        vm.applyFormation(Formation.SinglesBase)
        assertEquals(4, vm.uiState.value.frame.players.size)
    }

    @Test
    fun switchingModeWithOneFrameIsImmediate() {
        val vm = viewModel(FakeTacticRepository())
        vm.switchMode(TacticMode.Singles)
        val state = vm.uiState.value
        assertEquals(TacticMode.Singles, state.draft.mode)
        assertEquals(2, state.frame.players.size)
        assertNull(state.modeToConfirm)
    }

    @Test
    fun switchingModeWithSeveralFramesAsksFirst() {
        val vm = viewModel(FakeTacticRepository(listOf(saved)), 7)
        vm.switchMode(TacticMode.Singles)
        assertEquals(TacticMode.Singles, vm.uiState.value.modeToConfirm)
        assertEquals(TacticMode.Doubles, vm.uiState.value.draft.mode)

        vm.cancelMode()
        assertEquals(2, vm.uiState.value.draft.frames.size)

        vm.switchMode(TacticMode.Singles)
        vm.confirmMode(TacticMode.Singles)
        assertEquals(listOf(Formation.SinglesServe.frame()), vm.uiState.value.draft.frames)
    }

    @Test
    fun aNewPlayAsksForANameBeforeSaving() {
        val repository = FakeTacticRepository()
        val vm = viewModel(repository)
        vm.save()
        assertTrue(vm.uiState.value.isNaming)
        assertTrue(repository.plays.value.isEmpty())

        vm.rename("  Serve press  ")

        val play = repository.plays.value.single()
        assertEquals("Serve press", play.name)
        assertFalse(vm.uiState.value.isNew)
        assertFalse(vm.uiState.value.hasChanges)
    }

    @Test
    fun savingAgainUpdatesTheSamePlay() {
        val repository = FakeTacticRepository()
        val vm = viewModel(repository)
        vm.save()
        vm.rename("Serve press")
        vm.addFrame()
        vm.save()

        val play = repository.plays.value.single()
        assertEquals(2, play.frames.size)
    }

    @Test
    fun renamingDoesNotSave() {
        val repository = FakeTacticRepository(listOf(saved))
        val vm = viewModel(repository, 7)
        vm.startRename()
        vm.rename("Clear, then attack")
        assertEquals("Clear → attack", repository.plays.value.single().name)
        assertTrue(vm.uiState.value.hasChanges)
    }

    @Test
    fun playingNeedsTwoFramesAndEndsOnTheGivenFrame() {
        val single = viewModel(FakeTacticRepository())
        single.play()
        assertFalse(single.uiState.value.isPlaying)

        val vm = viewModel(FakeTacticRepository(listOf(saved)), 7)
        vm.play()
        assertTrue(vm.uiState.value.isPlaying)
        assertEquals(0, vm.uiState.value.frameIndex)
        vm.selectFrame(1) // ignored while playing
        assertEquals(0, vm.uiState.value.frameIndex)

        vm.stopPlaying(1)
        assertFalse(vm.uiState.value.isPlaying)
        assertEquals(1, vm.uiState.value.frameIndex)
    }

    @Test
    fun playAfterStopGoesOnFromThatFrame() {
        val three = saved.copy(frames = saved.frames + Formation.DoublesServe.frame())
        val vm = viewModel(FakeTacticRepository(listOf(three)), 7)
        vm.play()
        vm.stopPlaying(1) // stopped on frame 2 to talk

        vm.play()
        assertTrue(vm.uiState.value.isPlaying)
        assertEquals(1, vm.uiState.value.frameIndex)

        vm.stopPlaying(2) // ran to the end
        vm.play()
        assertEquals(0, vm.uiState.value.frameIndex) // from the last frame it starts over
    }

    @Test
    fun duplicatingSavesACopyAndEditsItLeavingTheOriginalAsSaved() {
        val repository = FakeTacticRepository(listOf(saved))
        val vm = viewModel(repository, 7)
        vm.selectFrame(1)
        vm.movePlayer(0, CourtPoint(0.1f, 0.9f)) // unsaved, goes into the copy
        vm.duplicate("Clear → attack (copy)")

        val plays = repository.plays.value
        assertEquals(2, plays.size)
        assertEquals(saved.frames, plays.single { it.id == 7L }.frames)
        val copy = plays.single { it.id != 7L }
        assertEquals("Clear → attack (copy)", copy.name)
        assertEquals(CourtPoint(0.1f, 0.9f), copy.frames[1].players[0])

        val state = vm.uiState.value
        assertEquals("Clear → attack (copy)", state.draft.name)
        assertFalse(state.hasChanges)
        assertEquals(1, state.frameIndex)
        assertTrue(state.isNaming) // to give the variant its own name
        vm.rename("Clear → attack, drive")
        assertEquals("Clear → attack, drive", repository.plays.value.single { it.id == copy.id }.name)
        assertEquals("Clear → attack", repository.plays.value.single { it.id == 7L }.name)

        vm.movePlayer(1, CourtPoint(0.2f, 0.95f))
        vm.save() // saves the copy, not the original
        assertEquals(saved.frames, repository.plays.value.single { it.id == 7L }.frames)
        assertEquals(CourtPoint(0.2f, 0.95f), repository.plays.value.single { it.id == copy.id }.frames[1].players[1])
    }

    @Test
    fun aNewPlayCannotBeDuplicated() {
        val repository = FakeTacticRepository()
        viewModel(repository).duplicate("x (copy)")
        assertTrue(repository.plays.value.isEmpty())
    }

    @Test
    fun deletingClosesTheBoard() {
        val repository = FakeTacticRepository(listOf(saved))
        val vm = viewModel(repository, 7)
        vm.delete()
        assertTrue(repository.plays.value.isEmpty())
        assertTrue(vm.uiState.value.isDone)
    }

    @Test
    fun focusUsesTheMoveToolAndDraggingThereIsAnEdit() {
        val vm = viewModel(FakeTacticRepository(listOf(saved)), 7)
        vm.selectTool(BoardTool.Arrow)
        vm.setFocused(true)
        assertTrue(vm.uiState.value.isFocused)
        assertEquals(BoardTool.Move, vm.uiState.value.tool)

        vm.movePlayer(1, CourtPoint(0.2f, 0.95f))
        vm.setFocused(false)

        assertFalse(vm.uiState.value.isFocused)
        assertTrue(vm.uiState.value.hasChanges)
        assertEquals(CourtPoint(0.2f, 0.95f), vm.uiState.value.frame.players[1])
    }
}
