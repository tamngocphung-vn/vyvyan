package com.vyvyan.badminton.ui.trainees

import androidx.lifecycle.SavedStateHandle
import com.vyvyan.badminton.domain.model.Hand
import com.vyvyan.badminton.domain.model.Level
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.testing.FakeTraineeRepository
import com.vyvyan.badminton.testing.MainDispatcherRule
import com.vyvyan.badminton.ui.components.Stickers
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

class TraineeEditorViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val now = LocalDate.of(2026, 11, 10).atTime(9, 0).toInstant(ZoneOffset.UTC)
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val vivian = Trainee(1, "Vivian", "Vi", 2017, Level.Beginner, Hand.Right, "eevee", Instant.EPOCH)

    private fun viewModel(repository: FakeTraineeRepository, traineeId: Long = 0) = TraineeEditorViewModel(
        SavedStateHandle(mapOf(TraineeEditorViewModel.TRAINEE_ID_ARG to traineeId)),
        repository,
        clock,
    )

    @Test
    fun `new trainee gets the first sticker nobody has`() {
        val vm = viewModel(FakeTraineeRepository(listOf(vivian.copy(avatarKey = Stickers.all[0].key))))

        val state = vm.uiState.value
        assertTrue(state.isNew)
        assertFalse(state.isLoading)
        assertEquals(Stickers.all[1].key, state.avatarKey)
        assertEquals(2026, state.maxBirthYear)
    }

    @Test
    fun `blank name shows an error and saves nothing`() {
        val repository = FakeTraineeRepository()
        val vm = viewModel(repository)

        vm.onNameChange("  ")
        vm.save()

        assertTrue(vm.uiState.value.showNameError)
        assertTrue(repository.trainees.value.isEmpty())
    }

    @Test
    fun `birth year outside the valid range is rejected`() {
        val repository = FakeTraineeRepository()
        val vm = viewModel(repository)
        vm.onNameChange("An")

        vm.onBirthYearChange("2031")
        vm.save()
        assertTrue(vm.uiState.value.showBirthYearError)

        vm.onBirthYearChange("1850")
        vm.save()
        assertTrue(vm.uiState.value.showBirthYearError)
        assertTrue(repository.trainees.value.isEmpty())
    }

    @Test
    fun `birth year keeps four digits only`() {
        val vm = viewModel(FakeTraineeRepository())
        vm.onBirthYearChange("20a17-9")

        assertEquals("2017", vm.uiState.value.birthYear)
    }

    @Test
    fun `saving a new trainee stores every field`() {
        val repository = FakeTraineeRepository()
        val vm = viewModel(repository)

        vm.onNameChange(" An ")
        vm.onNicknameChange("")
        vm.onBirthYearChange("2016")
        vm.onLevelChange(Level.Intermediate)
        vm.onHandChange(Hand.Left)
        vm.onAvatarChange("raichu")
        vm.save()

        val saved = repository.trainees.value.single()
        assertEquals("An", saved.name)
        assertNull(saved.nickname)
        assertEquals(2016, saved.birthYear)
        assertEquals(Level.Intermediate, saved.level)
        assertEquals(Hand.Left, saved.dominantHand)
        assertEquals("raichu", saved.avatarKey)
        assertEquals(now, saved.createdAt)
        assertTrue(vm.uiState.value.isDone)
    }

    @Test
    fun `editing keeps the original creation time`() {
        val repository = FakeTraineeRepository(listOf(vivian))
        val vm = viewModel(repository, traineeId = vivian.id)

        assertEquals("Vivian", vm.uiState.value.name)
        assertEquals("2017", vm.uiState.value.birthYear)

        vm.onNicknameChange("Vivi")
        vm.save()

        val saved = repository.trainees.value.single()
        assertEquals("Vivi", saved.nickname)
        assertEquals(Instant.EPOCH, saved.createdAt)
    }

    @Test
    fun `editing keeps the coach's note, which isn't on the form`() {
        val repository = FakeTraineeRepository(listOf(vivian.copy(coachNote = "Great footwork")))
        val vm = viewModel(repository, traineeId = vivian.id)

        vm.onNameChange("Vivi")
        vm.save()

        val saved = repository.trainees.value.single()
        assertEquals("Vivi", saved.name)
        assertEquals("Great footwork", saved.coachNote)
    }

    @Test
    fun `delete removes the trainee and closes`() {
        val repository = FakeTraineeRepository(listOf(vivian))
        val vm = viewModel(repository, traineeId = vivian.id)

        vm.delete()

        assertEquals(listOf(vivian.id), repository.deletedIds)
        assertTrue(vm.uiState.value.isDone)
    }

    @Test
    fun `missing trainee closes the editor`() {
        assertTrue(viewModel(FakeTraineeRepository(), traineeId = 42).uiState.value.isDone)
    }
}
