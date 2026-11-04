package com.vyvyan.badminton.testing

import com.vyvyan.badminton.domain.model.DayPlan
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.PlannedDrill
import com.vyvyan.badminton.domain.repository.PlanRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** Day plans in memory. [library] supplies drill names/categories for [addDrill]. */
class FakePlanRepository(private val library: List<Drill> = emptyList()) : PlanRepository {
    val dayPlans = MutableStateFlow<Map<LocalDate, DayPlan>>(emptyMap())
    private var nextPlannedId = 1000L

    /** Direct access for arranging tests: `days[date] = DayPlan(...)`. */
    val days = Days()

    inner class Days {
        operator fun set(date: LocalDate, plan: DayPlan) { dayPlans.value = dayPlans.value + (date to plan) }
        operator fun get(date: LocalDate): DayPlan? = dayPlans.value[date]
    }

    private fun update(date: LocalDate, change: (DayPlan) -> DayPlan) { days[date] = change(dayPlans.value[date] ?: DayPlan(date)) }

    private fun dateOf(plannedDrillId: Long) = dayPlans.value.values.first { day -> day.drills.any { it.id == plannedDrillId } }.date

    override suspend fun getDay(date: LocalDate) = dayPlans.value[date] ?: DayPlan(date)

    override fun observeRange(from: LocalDate, to: LocalDate): Flow<Map<LocalDate, DayPlan>> =
        dayPlans.map { plans -> plans.filterKeys { !it.isBefore(from) && !it.isAfter(to) } }

    override fun observeDay(date: LocalDate): Flow<DayPlan> = dayPlans.map { it[date] ?: DayPlan(date) }

    override fun observeAssignedDates(traineeId: Long): Flow<List<LocalDate>> =
        dayPlans.map { plans -> plans.values.filter { traineeId in it.assignedTraineeIds }.map { it.date }.sorted() }

    override fun observeAssignedDatesByTrainee(): Flow<Map<Long, List<LocalDate>>> =
        dayPlans.map { plans -> plans.values.flatMap { day -> day.assignedTraineeIds.map { it to day.date } }.groupBy({ it.first }, { it.second }) }

    override fun observeExcusedDatesByTrainee(): Flow<Map<Long, List<LocalDate>>> =
        dayPlans.map { plans -> plans.values.flatMap { day -> day.excusedTraineeIds.map { it to day.date } }.groupBy({ it.first }, { it.second }) }

    override suspend fun assign(traineeId: Long, date: LocalDate) =
        update(date) { it.copy(assignedTraineeIds = it.assignedTraineeIds + traineeId) }

    override suspend fun unassign(traineeId: Long, date: LocalDate) =
        update(date) { it.copy(assignedTraineeIds = it.assignedTraineeIds - traineeId, excusedTraineeIds = it.excusedTraineeIds - traineeId) }

    override suspend fun setExcused(traineeId: Long, date: LocalDate, excused: Boolean) =
        update(date) { if (excused) it.copy(excusedTraineeIds = it.excusedTraineeIds + traineeId) else it.copy(excusedTraineeIds = it.excusedTraineeIds - traineeId) }

    override suspend fun addDrill(date: LocalDate, drillId: Long, durationMin: Int?, reps: Int?, notes: String?): Long {
        val drill = library.first { it.id == drillId }
        val id = nextPlannedId++
        update(date) { day ->
            val position = (day.drills.maxOfOrNull { it.position } ?: -1) + 1
            day.copy(drills = day.drills + PlannedDrill(id, date, drillId, drill.name, drill.category, position, durationMin, reps, notes, drill.otherSkills))
        }
        return id
    }

    override suspend fun updateDrill(plannedDrillId: Long, durationMin: Int?, reps: Int?, notes: String?) =
        update(dateOf(plannedDrillId)) { day ->
            day.copy(drills = day.drills.map { if (it.id == plannedDrillId) it.copy(durationMin = durationMin, reps = reps, notes = notes) else it })
        }

    override suspend fun removeDrill(plannedDrillId: Long) =
        update(dateOf(plannedDrillId)) { day -> day.copy(drills = day.drills.filterNot { it.id == plannedDrillId }) }

    override suspend fun reorderDrills(date: LocalDate, orderedIds: List<Long>) =
        update(date) { day ->
            day.copy(drills = day.drills.map { drill -> drill.copy(position = orderedIds.indexOf(drill.id)) }.sortedBy { it.position })
        }

    override suspend fun replaceDays(plans: List<DayPlan>) = plans.forEach { days[it.date] = it }
}
