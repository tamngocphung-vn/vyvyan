package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.DayPlan
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.PlannedDrill
import com.vyvyan.badminton.domain.model.RecordDrill
import com.vyvyan.badminton.domain.model.TrainingRecord
import com.vyvyan.badminton.domain.repository.PlanRepository
import com.vyvyan.badminton.domain.repository.TrainingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class MarkTrainedUseCaseTest {

    private val today = LocalDate.of(2026, 11, 10)
    private val clock = Clock.fixed(today.atTime(18, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val trainee = 7L

    private val plans = FakePlanRepository()
    private val training = FakeTrainingRepository()
    private val markTrained = MarkTrainedUseCase(plans, training, clock)

    private fun planned(date: LocalDate, position: Int, name: String) =
        PlannedDrill(id = position.toLong(), date = date, drillId = 1, drillName = name, category = DrillCategory.Footwork, position = position)

    @Test
    fun `future date is rejected`() = runTest {
        val tomorrow = today.plusDays(1)
        plans.days[tomorrow] = DayPlan(tomorrow, assignedTraineeIds = setOf(trainee))

        assertEquals(MarkTrainedResult.FutureDate, markTrained(trainee, tomorrow))
        assertTrue(training.records.isEmpty())
    }

    @Test
    fun `unassigned trainee is rejected`() = runTest {
        plans.days[today] = DayPlan(today, assignedTraineeIds = setOf(99))

        assertEquals(MarkTrainedResult.NotAssigned, markTrained(trainee, today))
        assertTrue(training.records.isEmpty())
    }

    @Test
    fun `today is allowed and snapshots drills in day order`() = runTest {
        plans.days[today] = DayPlan(
            today,
            drills = listOf(planned(today, 1, "Smash ladder"), planned(today, 0, "Shadow footwork")),
            assignedTraineeIds = setOf(trainee),
        )

        assertEquals(MarkTrainedResult.Success, markTrained(trainee, today))

        val record = training.records.single()
        assertEquals(today, record.date)
        assertEquals(clock.instant(), record.completedAt)
        assertEquals(listOf("Shadow footwork", "Smash ladder"), record.drills.map { it.drillName })
    }

    @Test
    fun `past day is allowed`() = runTest {
        val lastWeek = today.minusDays(7)
        plans.days[lastWeek] = DayPlan(lastWeek, assignedTraineeIds = setOf(trainee))

        assertEquals(MarkTrainedResult.Success, markTrained(trainee, lastWeek))
        assertEquals(lastWeek, training.records.single().date)
    }

    @Test
    fun `ticking twice keeps the first snapshot`() = runTest {
        plans.days[today] = DayPlan(today, listOf(planned(today, 0, "Net kills")), setOf(trainee))
        markTrained(trainee, today)

        plans.days[today] = DayPlan(today, listOf(planned(today, 0, "Something else")), setOf(trainee))
        assertEquals(MarkTrainedResult.Success, markTrained(trainee, today))

        assertEquals(listOf("Net kills"), training.records.single().drills.map { it.drillName })
    }
}

private class FakePlanRepository : PlanRepository {
    val days = mutableMapOf<LocalDate, DayPlan>()

    override suspend fun getDay(date: LocalDate) = days[date] ?: DayPlan(date)

    override fun observeRange(from: LocalDate, to: LocalDate): Flow<Map<LocalDate, DayPlan>> = flowOf(days.toMap())
    override fun observeDay(date: LocalDate): Flow<DayPlan> = flowOf(days[date] ?: DayPlan(date))
    override fun observeAssignedDates(traineeId: Long): Flow<List<LocalDate>> = flowOf(emptyList())
    override suspend fun addDrill(date: LocalDate, drillId: Long, durationMin: Int?, reps: Int?, notes: String?) = 0L
    override suspend fun updateDrill(plannedDrillId: Long, durationMin: Int?, reps: Int?, notes: String?) = Unit
    override suspend fun removeDrill(plannedDrillId: Long) = Unit
    override suspend fun reorderDrills(date: LocalDate, orderedIds: List<Long>) = Unit
    override suspend fun assign(traineeId: Long, date: LocalDate) = Unit
    override suspend fun unassign(traineeId: Long, date: LocalDate) = Unit
}

private class FakeTrainingRepository : TrainingRepository {
    val records = mutableListOf<TrainingRecord>()

    override suspend fun isTrained(traineeId: Long, date: LocalDate) =
        records.any { it.traineeId == traineeId && it.date == date }

    override suspend fun saveRecord(traineeId: Long, date: LocalDate, completedAt: Instant, drills: List<RecordDrill>) {
        records += TrainingRecord(traineeId = traineeId, date = date, completedAt = completedAt, drills = drills)
    }

    override suspend fun deleteRecord(traineeId: Long, date: LocalDate) {
        records.removeAll { it.traineeId == traineeId && it.date == date }
    }

    override fun observeRecords(traineeId: Long): Flow<List<TrainingRecord>> = flowOf(records.filter { it.traineeId == traineeId })
    override fun observeTrainedTraineeIds(date: LocalDate): Flow<Set<Long>> =
        flowOf(records.filter { it.date == date }.map { it.traineeId }.toSet())
}
