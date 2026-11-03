package com.vyvyan.badminton.testing

import com.vyvyan.badminton.domain.model.DayPlan
import com.vyvyan.badminton.domain.repository.PlanRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** Day plans in memory. Drill editing methods are no-ops until a test needs them. */
class FakePlanRepository : PlanRepository {
    val dayPlans = MutableStateFlow<Map<LocalDate, DayPlan>>(emptyMap())

    /** Direct access for arranging tests: `days[date] = DayPlan(...)`. */
    val days = Days()

    inner class Days {
        operator fun set(date: LocalDate, plan: DayPlan) { dayPlans.value = dayPlans.value + (date to plan) }
        operator fun get(date: LocalDate): DayPlan? = dayPlans.value[date]
    }

    override suspend fun getDay(date: LocalDate) = dayPlans.value[date] ?: DayPlan(date)

    override fun observeRange(from: LocalDate, to: LocalDate): Flow<Map<LocalDate, DayPlan>> =
        dayPlans.map { plans -> plans.filterKeys { !it.isBefore(from) && !it.isAfter(to) } }

    override fun observeDay(date: LocalDate): Flow<DayPlan> = dayPlans.map { it[date] ?: DayPlan(date) }

    override fun observeAssignedDates(traineeId: Long): Flow<List<LocalDate>> =
        dayPlans.map { plans -> plans.values.filter { traineeId in it.assignedTraineeIds }.map { it.date }.sorted() }

    override fun observeAssignedDatesByTrainee(): Flow<Map<Long, List<LocalDate>>> =
        dayPlans.map { plans ->
            plans.values
                .flatMap { day -> day.assignedTraineeIds.map { it to day.date } }
                .groupBy({ it.first }, { it.second })
        }

    override suspend fun assign(traineeId: Long, date: LocalDate) {
        val day = getDay(date)
        days[date] = day.copy(assignedTraineeIds = day.assignedTraineeIds + traineeId)
    }

    override suspend fun unassign(traineeId: Long, date: LocalDate) {
        val day = getDay(date)
        days[date] = day.copy(assignedTraineeIds = day.assignedTraineeIds - traineeId)
    }

    override suspend fun addDrill(date: LocalDate, drillId: Long, durationMin: Int?, reps: Int?, notes: String?) = 0L
    override suspend fun updateDrill(plannedDrillId: Long, durationMin: Int?, reps: Int?, notes: String?) = Unit
    override suspend fun removeDrill(plannedDrillId: Long) = Unit
    override suspend fun reorderDrills(date: LocalDate, orderedIds: List<Long>) = Unit
}
