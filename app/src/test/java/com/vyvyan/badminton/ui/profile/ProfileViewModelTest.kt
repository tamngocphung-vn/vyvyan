package com.vyvyan.badminton.ui.profile

import androidx.lifecycle.SavedStateHandle
import com.vyvyan.badminton.domain.Badge
import com.vyvyan.badminton.domain.DayStatus
import com.vyvyan.badminton.domain.EarnedBadge
import com.vyvyan.badminton.domain.Streaks
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.RecordDrill
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.testing.FakeClipRepository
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 11, 10)
    private val clock = Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

    private val vivian = Trainee(1, "Vivian", avatarKey = "eevee", createdAt = Instant.EPOCH)
    private val an = Trainee(2, "An", avatarKey = "raichu", createdAt = Instant.EPOCH)

    private val trainees = FakeTraineeRepository(listOf(vivian, an))
    private val plans = FakePlanRepository()
    private val clips = FakeClipRepository()
    private val training = FakeTrainingRepository()

    private fun TestScope.viewModel(traineeId: Long = vivian.id): ProfileViewModel {
        val vm = ProfileViewModel(
            SavedStateHandle(mapOf(ProfileViewModel.TRAINEE_ID_ARG to traineeId)),
            trainees,
            clips,
            plans,
            training,
            clock,
        )
        // uiState is WhileSubscribed: keep a collector running.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    private suspend fun trained(traineeId: Long, date: LocalDate, vararg minutes: Int?) {
        plans.assign(traineeId, date)
        training.saveRecord(traineeId, date, Instant.EPOCH, minutes.map { RecordDrill("Clear", DrillCategory.Clear, it) })
    }

    @Test
    fun `stats count this trainee's sessions and minutes`() = runTest {
        trained(vivian.id, LocalDate.of(2026, 10, 20), 15, 10)
        trained(vivian.id, today.minusDays(5), 20, null) // a drill without a duration adds nothing
        trained(vivian.id, today.minusDays(1))
        trained(an.id, today.minusDays(1), 60) // someone else's session

        val state = viewModel().uiState.value

        assertEquals(3, state.totalSessions)
        assertEquals(45, state.progress.totalMinutes)
    }

    @Test
    fun `a picked video waits for its details, then is added to this trainee`() = runTest {
        val vm = viewModel()

        vm.clipPicked("content://video")
        assertEquals("content://video", vm.uiState.value.clipToAdd)
        assertTrue(vm.uiState.value.clips.isEmpty())

        vm.addClip(ClipShot.StickSmash, today.minusDays(2))

        val clip = vm.uiState.value.clips.single()
        assertEquals(vivian.id, clip.traineeId)
        assertEquals(ClipShot.StickSmash, clip.shot)
        assertEquals(today.minusDays(2), clip.recordedOn)
        assertEquals(null, vm.uiState.value.clipToAdd)
        assertFalse(vm.uiState.value.clipAddFailed)
    }

    @Test
    fun `cancelling a picked video adds nothing`() = runTest {
        val vm = viewModel()

        vm.clipPicked("content://video")
        vm.cancelAddClip()

        assertEquals(null, vm.uiState.value.clipToAdd)
        assertTrue(vm.uiState.value.clips.isEmpty())
    }

    @Test
    fun `a video that can't be read says so, until the next one is picked`() = runTest {
        clips.addSucceeds = false
        val vm = viewModel()

        vm.clipPicked("content://broken")
        vm.addClip(ClipShot.Smash, today)
        assertTrue(vm.uiState.value.clipAddFailed)
        assertTrue(vm.uiState.value.clips.isEmpty())

        vm.clipPicked("content://other")
        assertFalse(vm.uiState.value.clipAddFailed)
    }

    @Test
    fun `clips show only for this trainee`() = runTest {
        clips.add(an.id, "content://theirs", ClipShot.Clear, today)

        assertTrue(viewModel().uiState.value.clips.isEmpty())
    }

    @Test
    fun `badges use only this trainee's sessions`() = runTest {
        trained(an.id, today.minusDays(2), 20 * 60)

        assertTrue(viewModel().uiState.value.badges.isEmpty())

        trained(vivian.id, today.minusDays(1), 20 * 60)

        assertEquals(
            listOf(EarnedBadge(Badge.FirstServe, today.minusDays(1)), EarnedBadge(Badge.CourtExplorer, today.minusDays(1))),
            viewModel().uiState.value.badges,
        )
    }

    @Test
    fun `progress and training days use only this trainee's sessions`() = runTest {
        val date = today.minusDays(5)
        trained(vivian.id, date, 15, 10)
        trained(vivian.id, today.minusDays(1))
        trained(an.id, today.minusDays(2), 60)

        val state = viewModel().uiState.value

        assertEquals(listOf(DrillCategory.Clear), state.progress.skills.map { it.skill })
        assertEquals(25, state.progress.skills.single().minutes)
        assertEquals(mapOf(date to 25, today.minusDays(1) to 0), state.trainedMinutes)
    }

    @Test
    fun `streaks skip excused days and break on missed ones`() = runTest {
        trained(vivian.id, today.minusDays(9))
        trained(vivian.id, today.minusDays(8))
        plans.assign(vivian.id, today.minusDays(7)) // missed
        trained(vivian.id, today.minusDays(3))
        plans.assign(vivian.id, today.minusDays(2))
        plans.setExcused(vivian.id, today.minusDays(2), true)
        trained(vivian.id, today.minusDays(1))
        plans.assign(vivian.id, today) // not ticked yet today

        assertEquals(Streaks(current = 2, best = 2), viewModel().uiState.value.streaks)
    }

    @Test
    fun `calendar shows each day's status`() = runTest {
        trained(vivian.id, today.minusDays(3))
        plans.assign(vivian.id, today.minusDays(2))
        plans.setExcused(vivian.id, today.minusDays(2), true)
        plans.assign(vivian.id, today.minusDays(1))
        plans.assign(vivian.id, today.plusDays(1))
        plans.assign(an.id, today.plusDays(2)) // someone else's day

        assertEquals(
            mapOf(
                today.minusDays(3) to DayStatus.Trained,
                today.minusDays(2) to DayStatus.Excused,
                today.minusDays(1) to DayStatus.Missed,
                today.plusDays(1) to DayStatus.Scheduled,
            ),
            viewModel().uiState.value.days,
        )
    }

    @Test
    fun `no next session unless the coach assigned one`() = runTest {
        plans.assign(an.id, today.plusDays(1)) // someone else's day
        plans.assign(vivian.id, today.minusDays(1)) // past, not ticked: missed, not upcoming

        assertNull(viewModel().uiState.value.nextSession)
    }

    @Test
    fun `next session is the soonest assigned day`() = runTest {
        plans.assign(vivian.id, today.plusDays(9))
        plans.assign(vivian.id, today.plusDays(2))

        assertEquals(today.plusDays(2), viewModel().uiState.value.nextSession)
    }

    @Test
    fun `today is the next session until it's marked`() = runTest {
        plans.assign(vivian.id, today)
        plans.assign(vivian.id, today.plusDays(2))
        val vm = viewModel()
        assertEquals(today, vm.uiState.value.nextSession)

        training.saveRecord(vivian.id, today, Instant.EPOCH, emptyList())

        assertEquals(today.plusDays(2), vm.uiState.value.nextSession)
    }

    @Test
    fun `an excused today isn't the next session`() = runTest {
        plans.assign(vivian.id, today)
        plans.setExcused(vivian.id, today, true)

        assertNull(viewModel().uiState.value.nextSession)
    }

    @Test
    fun `history lists newest first with the snapshot drills`() = runTest {
        trained(vivian.id, today.minusDays(5), 15)
        trained(vivian.id, today.minusDays(1), 20)

        val history = viewModel().uiState.value.history

        assertEquals(listOf(today.minusDays(1), today.minusDays(5)), history.map { it.date })
        assertEquals(listOf(20), history.first().drills.map { it.durationMin })
    }

    @Test
    fun `changing month keeps the stats and today returns to the current month`() = runTest {
        trained(vivian.id, today.minusDays(1), 15)
        val vm = viewModel()

        vm.showPreviousMonth()
        vm.showPreviousMonth()
        assertEquals(YearMonth.of(2026, 9), vm.uiState.value.month)
        assertEquals(1, vm.uiState.value.totalSessions)

        vm.showNextMonth()
        assertEquals(YearMonth.of(2026, 10), vm.uiState.value.month)

        vm.showToday()
        assertEquals(YearMonth.of(2026, 11), vm.uiState.value.month)
    }

    @Test
    fun `changing the avatar saves it and keeps the other fields`() = runTest {
        val vm = viewModel()

        vm.setAvatar("snorlax")

        val saved = trainees.trainees.value.first { it.id == vivian.id }
        assertEquals(vivian.copy(avatarKey = "snorlax"), saved)
        assertEquals("snorlax", vm.uiState.value.trainee?.avatarKey)
    }

    @Test
    fun `the coach's note is trimmed, and clearing it removes it`() = runTest {
        val vm = viewModel()

        vm.setCoachNote("  Keep working on the backhand clear\n")
        assertEquals("Keep working on the backhand clear", vm.uiState.value.trainee?.coachNote)
        assertEquals(vivian.name, vm.uiState.value.trainee?.name)

        vm.setCoachNote("   ")
        assertNull(vm.uiState.value.trainee?.coachNote)
    }

    @Test
    fun `changing the avatar keeps the coach's note`() = runTest {
        val vm = viewModel()
        vm.setCoachNote("Great footwork")

        vm.setAvatar("snorlax")

        assertEquals("Great footwork", vm.uiState.value.trainee?.coachNote)
    }

    @Test
    fun `deleting the trainee closes the profile`() = runTest {
        val vm = viewModel()
        assertFalse(vm.uiState.value.isGone)

        trainees.delete(vivian.id)

        assertTrue(vm.uiState.value.isGone)
    }
}
