package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.DayPlan
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.PlannedDrill
import com.vyvyan.badminton.testing.FakeDrillRepository
import com.vyvyan.badminton.testing.FakePlanRepository
import com.vyvyan.badminton.testing.FakeTrainingRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class CopyWeekUseCaseTest {

    // A Tuesday, so this week starting on Monday has one day before today.
    private val today = LocalDate.of(2026, 11, 10)
    private val thisWeek = LocalDate.of(2026, 11, 9)
    private val nextWeek = thisWeek.plusWeeks(1)
    private val clock = Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

    private val plans = FakePlanRepository()
    private val drills = FakeDrillRepository(listOf(Drill(1, "Clear", DrillCategory.Clear), Drill(2, "Smash", DrillCategory.Smash)))
    private val training = FakeTrainingRepository()
    private val useCase = CopyWeekUseCase(plans, drills, training, clock)

    private fun day(date: LocalDate) = checkNotNull(plans.days[date])

    private fun planned(date: LocalDate, drillId: Long, position: Int, durationMin: Int? = null, reps: Int? = null, notes: String? = null) =
        PlannedDrill(100L + position, date, drillId, "Drill $drillId", DrillCategory.Clear, position, durationMin, reps, notes)

    @Test
    fun `copies drills in order with their details and the assigned trainees`() = runTest {
        val source = nextWeek.minusWeeks(1)
        plans.days[source] = DayPlan(
            source,
            listOf(planned(source, 2, 1, durationMin = 10), planned(source, 1, 0, durationMin = 15, reps = 20, notes = "High")),
            assignedTraineeIds = setOf(1, 2),
        )

        val copied = useCase.copy(nextWeek, replacePlannedDays = false)

        assertEquals(1, copied)
        val copy = day(nextWeek)
        assertEquals(listOf(1L, 2L), copy.drills.map { it.drillId })
        assertEquals(listOf(0, 1), copy.drills.map { it.position })
        assertEquals(nextWeek, copy.drills.first().date)
        assertEquals(15, copy.drills.first().durationMin)
        assertEquals(20, copy.drills.first().reps)
        assertEquals("High", copy.drills.first().notes)
        assertEquals(setOf(1L, 2L), copy.assignedTraineeIds)
    }

    @Test
    fun `excused marks aren't copied`() = runTest {
        val source = nextWeek.minusWeeks(1)
        plans.days[source] = DayPlan(source, assignedTraineeIds = setOf(1, 2), excusedTraineeIds = setOf(2))

        useCase.copy(nextWeek, replacePlannedDays = false)

        assertEquals(setOf(1L, 2L), day(nextWeek).assignedTraineeIds)
        assertTrue(day(nextWeek).excusedTraineeIds.isEmpty())
    }

    @Test
    fun `days before today don't change but today does`() = runTest {
        val yesterdaySource = thisWeek.minusWeeks(1)
        val todaySource = today.minusWeeks(1)
        plans.days[yesterdaySource] = DayPlan(yesterdaySource, assignedTraineeIds = setOf(1))
        plans.days[todaySource] = DayPlan(todaySource, assignedTraineeIds = setOf(1))

        val copied = useCase.copy(thisWeek, replacePlannedDays = false)

        assertEquals(1, copied)
        assertNull(plans.days[thisWeek])
        assertEquals(setOf(1L), day(today).assignedTraineeIds)
    }

    @Test
    fun `deleted drills aren't copied`() = runTest {
        val source = nextWeek.minusWeeks(1)
        plans.days[source] = DayPlan(source, listOf(planned(source, 99, 0), planned(source, 2, 1)))

        useCase.copy(nextWeek, replacePlannedDays = false)

        assertEquals(listOf(2L), day(nextWeek).drills.map { it.drillId })
        assertEquals(0, day(nextWeek).drills.single().position)
    }

    @Test
    fun `a source day with only deleted drills and no trainees counts as nothing`() = runTest {
        val source = nextWeek.minusWeeks(1)
        plans.days[source] = DayPlan(source, listOf(planned(source, 99, 0)))

        assertFalse(useCase.preview(nextWeek).hasSomethingToCopy)
    }

    @Test
    fun `a day with nothing planned last week keeps this week's plan`() = runTest {
        val kept = DayPlan(nextWeek, assignedTraineeIds = setOf(7))
        plans.days[nextWeek] = kept

        val copied = useCase.copy(nextWeek, replacePlannedDays = true)

        assertEquals(0, copied)
        assertEquals(kept, plans.days[nextWeek])
    }

    @Test
    fun `preview separates empty days from days that already have a plan`() = runTest {
        val monday = nextWeek
        val tuesday = nextWeek.plusDays(1)
        plans.days[monday.minusWeeks(1)] = DayPlan(monday.minusWeeks(1), assignedTraineeIds = setOf(1))
        plans.days[tuesday.minusWeeks(1)] = DayPlan(tuesday.minusWeeks(1), assignedTraineeIds = setOf(1))
        plans.days[tuesday] = DayPlan(tuesday, assignedTraineeIds = setOf(2))

        assertEquals(WeekCopyPreview(nextWeek, emptyDays = 1, plannedDays = 1), useCase.preview(nextWeek))
    }

    @Test
    fun `keeping planned days fills only the empty ones`() = runTest {
        val monday = nextWeek
        val tuesday = nextWeek.plusDays(1)
        plans.days[monday.minusWeeks(1)] = DayPlan(monday.minusWeeks(1), assignedTraineeIds = setOf(1))
        plans.days[tuesday.minusWeeks(1)] = DayPlan(tuesday.minusWeeks(1), assignedTraineeIds = setOf(1))
        plans.days[tuesday] = DayPlan(tuesday, assignedTraineeIds = setOf(2))

        val copied = useCase.copy(nextWeek, replacePlannedDays = false)

        assertEquals(1, copied)
        assertEquals(setOf(1L), day(monday).assignedTraineeIds)
        assertEquals(setOf(2L), day(tuesday).assignedTraineeIds)
    }

    @Test
    fun `replacing swaps the planned day for last week's plan`() = runTest {
        val source = nextWeek.minusWeeks(1)
        plans.days[source] = DayPlan(source, listOf(planned(source, 1, 0)), setOf(1))
        plans.days[nextWeek] = DayPlan(nextWeek, listOf(planned(nextWeek, 2, 0)), setOf(2))

        useCase.copy(nextWeek, replacePlannedDays = true)

        assertEquals(listOf(1L), day(nextWeek).drills.map { it.drillId })
        assertEquals(setOf(1L), day(nextWeek).assignedTraineeIds)
    }

    @Test
    fun `today is left alone when someone is already marked trained`() = runTest {
        val source = today.minusWeeks(1)
        plans.days[source] = DayPlan(source, listOf(planned(source, 1, 0)), setOf(1))
        val marked = DayPlan(today, listOf(planned(today, 2, 0)), setOf(2))
        plans.days[today] = marked
        training.saveRecord(2, today, Instant.EPOCH, emptyList())

        val copied = useCase.copy(thisWeek, replacePlannedDays = true)

        assertEquals(0, copied)
        assertEquals(marked, plans.days[today])
        assertEquals(1, training.records.size)
    }

    @Test
    fun `today is left alone when someone is already marked excused`() = runTest {
        val source = today.minusWeeks(1)
        plans.days[source] = DayPlan(source, assignedTraineeIds = setOf(1))
        val marked = DayPlan(today, assignedTraineeIds = setOf(2), excusedTraineeIds = setOf(2))
        plans.days[today] = marked

        assertEquals(0, useCase.copy(thisWeek, replacePlannedDays = true))
        assertEquals(marked, plans.days[today])
    }
}
