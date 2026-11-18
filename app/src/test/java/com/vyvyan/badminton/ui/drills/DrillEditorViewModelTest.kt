package com.vyvyan.badminton.ui.drills

import androidx.lifecycle.SavedStateHandle
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.DrillFormat
import com.vyvyan.badminton.domain.model.Level
import com.vyvyan.badminton.domain.model.RecordDrill
import com.vyvyan.badminton.domain.model.TrainingRecord
import com.vyvyan.badminton.testing.FakeDrillRepository
import com.vyvyan.badminton.testing.FakeTrainingRepository
import com.vyvyan.badminton.testing.MainDispatcherRule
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

class DrillEditorViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 11, 10)
    private val clock = Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val smash = Drill(4, "Smash", DrillCategory.Smash, 10, null, "Steep shots")

    private fun viewModel(repository: FakeDrillRepository, drillId: Long?, training: FakeTrainingRepository = FakeTrainingRepository()) =
        DrillEditorViewModel(
            SavedStateHandle(if (drillId == null) emptyMap() else mapOf(DrillEditorViewModel.DRILL_ID_ARG to drillId)),
            repository,
            training,
            clock,
        )

    /** Two past sessions with the drill tagged Drop shot by mistake, and one with another drill. */
    private val drive = Drill(7, "Drive", DrillCategory.Drop, 10)

    private fun trainingWithDrive() = FakeTrainingRepository().apply {
        recordsFlow.value = listOf(
            TrainingRecord(1, 1, today.minusDays(2), Instant.EPOCH, listOf(RecordDrill("Drive", DrillCategory.Drop, 10, drillId = drive.id))),
            TrainingRecord(2, 1, today.minusDays(1), Instant.EPOCH, listOf(RecordDrill("Drive", DrillCategory.Drop, 10, drillId = drive.id))),
            TrainingRecord(3, 1, today.minusDays(1), Instant.EPOCH, listOf(RecordDrill("Drop shot", DrillCategory.Drop, 10, drillId = 8))),
        )
    }

    private fun FakeTrainingRepository.skillsOf(drillName: String) =
        records.flatMap { it.drills }.filter { it.drillName == drillName }.map { it.skills }.toSet()

    @Test
    fun `changing a trained drill's skills asks first, and yes corrects its past sessions`() {
        val training = trainingWithDrive()
        val drills = FakeDrillRepository(listOf(drive))
        val vm = viewModel(drills, drive.id, training)

        vm.onSkillToggle(DrillCategory.Drop)
        vm.onSkillToggle(DrillCategory.Drive)
        vm.save()

        assertEquals(2, vm.uiState.value.pastSessionsToFix)
        assertEquals(DrillCategory.Drop, drills.drills.value.single().category) // nothing saved yet

        vm.saveWithPastSessions(fix = true)

        assertEquals(DrillCategory.Drive, drills.drills.value.single().category)
        assertEquals(setOf(setOf(DrillCategory.Drive)), training.skillsOf("Drive"))
        assertEquals(setOf(setOf(DrillCategory.Drop)), training.skillsOf("Drop shot")) // other drills untouched
        assertTrue(vm.uiState.value.isDone)
    }

    @Test
    fun `answering only from now on keeps past sessions as they were`() {
        val training = trainingWithDrive()
        val drills = FakeDrillRepository(listOf(drive))
        val vm = viewModel(drills, drive.id, training)

        vm.onSkillToggle(DrillCategory.Drive)
        vm.save()
        vm.saveWithPastSessions(fix = false)

        assertEquals(setOf(DrillCategory.Drop, DrillCategory.Drive), drills.drills.value.single().skills)
        assertEquals(setOf(setOf(DrillCategory.Drop)), training.skillsOf("Drive"))
        assertTrue(vm.uiState.value.isDone)
    }

    @Test
    fun `cancelling the question saves nothing and keeps editing`() {
        val training = trainingWithDrive()
        val drills = FakeDrillRepository(listOf(drive))
        val vm = viewModel(drills, drive.id, training)

        vm.onSkillToggle(DrillCategory.Drive)
        vm.save()
        vm.cancelPastSessionsQuestion()

        assertNull(vm.uiState.value.pastSessionsToFix)
        assertFalse(vm.uiState.value.isDone)
        assertEquals(setOf(DrillCategory.Drop), drills.drills.value.single().skills)
    }

    @Test
    fun `no question when the skills stay the same or the drill was never trained`() {
        val training = trainingWithDrive()
        val drills = FakeDrillRepository(listOf(drive, smash))

        val sameSkills = viewModel(drills, drive.id, training)
        sameSkills.onMinutesChange("15")
        sameSkills.save()
        assertNull(sameSkills.uiState.value.pastSessionsToFix)
        assertTrue(sameSkills.uiState.value.isDone)

        val neverTrained = viewModel(drills, smash.id, training)
        neverTrained.onSkillToggle(DrillCategory.Clear)
        neverTrained.save()
        assertNull(neverTrained.uiState.value.pastSessionsToFix)
        assertTrue(neverTrained.uiState.value.isDone)
    }

    @Test
    fun `new drill starts empty`() {
        val state = viewModel(FakeDrillRepository(), drillId = null).uiState.value

        assertTrue(state.isNew)
        assertFalse(state.isLoading)
        assertEquals("", state.name)
    }

    @Test
    fun `blank name shows an error and saves nothing`() {
        val repository = FakeDrillRepository()
        val vm = viewModel(repository, drillId = 0)

        vm.onNameChange("   ")
        vm.save()

        assertTrue(vm.uiState.value.showNameError)
        assertFalse(vm.uiState.value.isDone)
        assertTrue(repository.drills.value.isEmpty())
    }

    @Test
    fun `typing clears the name error`() {
        val vm = viewModel(FakeDrillRepository(), drillId = 0)
        vm.save()
        vm.onNameChange("D")

        assertFalse(vm.uiState.value.showNameError)
    }

    @Test
    fun `saving a new drill trims text and parses numbers`() {
        val repository = FakeDrillRepository()
        val vm = viewModel(repository, drillId = 0)

        vm.onNameChange("  Shadow footwork ")
        vm.onSkillToggle(DrillCategory.Footwork)
        vm.onMinutesChange("15")
        vm.onRepsChange("0")
        vm.onDescriptionChange("  ")
        vm.save()

        val saved = repository.drills.value.single()
        assertEquals("Shadow footwork", saved.name)
        assertEquals(DrillCategory.Footwork, saved.category)
        assertEquals(15, saved.defaultDurationMin)
        assertNull(saved.defaultReps) // 0 means "not set"
        assertNull(saved.description)
        assertTrue(vm.uiState.value.isDone)
    }

    @Test
    fun `a drill needs at least one skill`() {
        val repository = FakeDrillRepository()
        val vm = viewModel(repository, drillId = 0)

        vm.onNameChange("Shadow footwork")
        vm.save()
        assertTrue(vm.uiState.value.showSkillsError)
        assertFalse(vm.uiState.value.showNameError)
        assertTrue(repository.drills.value.isEmpty())

        vm.onSkillToggle(DrillCategory.Footwork)
        assertFalse(vm.uiState.value.showSkillsError)
        vm.onSkillToggle(DrillCategory.Footwork) // unticking the only skill
        vm.save()
        assertTrue(vm.uiState.value.showSkillsError)
        assertTrue(repository.drills.value.isEmpty())
    }

    @Test
    fun `saving stores every tag, with the first skill as the category`() {
        val repository = FakeDrillRepository()
        val vm = viewModel(repository, drillId = 0)

        vm.onNameChange("Jump smash")
        vm.onSkillToggle(DrillCategory.Smash)
        vm.onSkillToggle(DrillCategory.Footwork)
        vm.onLevelToggle(Level.Intermediate)
        vm.onFormatToggle(DrillFormat.Solo)
        vm.onFormatToggle(DrillFormat.Doubles)
        vm.save()

        val saved = repository.drills.value.single()
        assertEquals(DrillCategory.Smash, saved.category)
        assertEquals(setOf(DrillCategory.Footwork), saved.otherSkills)
        assertEquals(Level.Intermediate, saved.level)
        assertEquals(setOf(DrillFormat.Solo, DrillFormat.Doubles), saved.formats)
    }

    @Test
    fun `tapping the selected level clears it and another replaces it`() {
        val vm = viewModel(FakeDrillRepository(), drillId = 0)

        vm.onLevelToggle(Level.Beginner)
        vm.onLevelToggle(Level.Advanced)
        assertEquals(Level.Advanced, vm.uiState.value.level)

        vm.onLevelToggle(Level.Advanced)
        assertNull(vm.uiState.value.level)
    }

    @Test
    fun `editing keeps the tags, and the main skill while it stays ticked`() {
        val drill = smash.copy(otherSkills = setOf(DrillCategory.Footwork), level = Level.Advanced, formats = setOf(DrillFormat.Doubles))
        val repository = FakeDrillRepository(listOf(drill))
        val vm = viewModel(repository, drillId = drill.id)

        vm.onSkillToggle(DrillCategory.Clear)
        vm.save()

        val saved = repository.drills.value.single()
        assertEquals(DrillCategory.Smash, saved.category)
        assertEquals(setOf(DrillCategory.Footwork, DrillCategory.Clear), saved.otherSkills)
        assertEquals(Level.Advanced, saved.level)
        assertEquals(setOf(DrillFormat.Doubles), saved.formats)
    }

    @Test
    fun `unticking the main skill makes the next one the category`() {
        val drill = smash.copy(otherSkills = setOf(DrillCategory.Footwork))
        val repository = FakeDrillRepository(listOf(drill))
        val vm = viewModel(repository, drillId = drill.id)

        vm.onSkillToggle(DrillCategory.Smash)
        vm.save()

        val saved = repository.drills.value.single()
        assertEquals(DrillCategory.Footwork, saved.category)
        assertTrue(saved.otherSkills.isEmpty())
    }

    @Test
    fun `number fields keep digits only, max three`() {
        val vm = viewModel(FakeDrillRepository(), drillId = 0)
        vm.onMinutesChange("1a2-34")

        assertEquals("123", vm.uiState.value.minutes)
    }

    @Test
    fun `editing loads the drill and saves over it`() {
        val repository = FakeDrillRepository(listOf(smash))
        val vm = viewModel(repository, drillId = smash.id)

        val loaded = vm.uiState.value
        assertFalse(loaded.isNew)
        assertEquals("Smash", loaded.name)
        assertEquals("10", loaded.minutes)

        vm.onNameChange("Jump smash")
        vm.save()

        assertEquals(listOf("Jump smash"), repository.drills.value.map { it.name })
        assertEquals(smash.id, repository.drills.value.single().id)
    }

    @Test
    fun `missing drill closes the editor`() {
        val vm = viewModel(FakeDrillRepository(), drillId = 99)

        assertTrue(vm.uiState.value.isDone)
    }

    @Test
    fun `delete passes today from the clock`() {
        val repository = FakeDrillRepository(listOf(smash))
        val vm = viewModel(repository, drillId = smash.id)

        vm.delete()

        assertEquals(listOf(smash.id to today), repository.deleted)
        assertTrue(vm.uiState.value.isDone)
    }
}
