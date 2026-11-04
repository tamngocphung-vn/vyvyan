package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.DayPlan
import com.vyvyan.badminton.domain.repository.DrillRepository
import com.vyvyan.badminton.domain.repository.PlanRepository
import com.vyvyan.badminton.domain.repository.TrainingRepository
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** What copying onto the week starting on [weekStart] would do: days it fills, and days it would replace. */
data class WeekCopyPreview(val weekStart: LocalDate, val emptyDays: Int, val plannedDays: Int) {
    val hasSomethingToCopy: Boolean get() = emptyDays + plannedDays > 0
}

/**
 * Copies the week before [WeekCopyPreview.weekStart] onto that week, day by day: the drills with their
 * minutes, reps and notes, and the assigned trainees.
 * - Only today and later days change. Past days stay as they are.
 * - Trained and Excused marks aren't copied, and a day that already has marks is left alone.
 * - Deleted drills aren't copied. Days with nothing planned last week don't clear anything.
 */
class CopyWeekUseCase @Inject constructor(
    private val planRepository: PlanRepository,
    private val drillRepository: DrillRepository,
    private val trainingRepository: TrainingRepository,
    private val clock: Clock,
) {
    suspend fun preview(weekStart: LocalDate): WeekCopyPreview {
        val days = dayCopies(weekStart)
        val planned = days.count { it.targetHasPlan }
        return WeekCopyPreview(weekStart, emptyDays = days.size - planned, plannedDays = planned)
    }

    /** Returns how many days were written. With [replacePlannedDays] false, only empty days are filled. */
    suspend fun copy(weekStart: LocalDate, replacePlannedDays: Boolean): Int {
        val days = dayCopies(weekStart).filter { replacePlannedDays || !it.targetHasPlan }
        planRepository.replaceDays(days.map { it.plan })
        return days.size
    }

    private class DayCopy(val plan: DayPlan, val targetHasPlan: Boolean)

    private suspend fun dayCopies(weekStart: LocalDate): List<DayCopy> {
        val today = LocalDate.now(clock)
        val libraryIds = drillRepository.observeAll().first().map { it.id }.toSet()
        return (0L until DAYS_IN_WEEK).mapNotNull { offset ->
            val date = weekStart.plusDays(offset)
            if (date.isBefore(today)) return@mapNotNull null

            val source = planRepository.getDay(date.minusWeeks(1))
            val drills = source.drills
                .filter { it.drillId in libraryIds }
                .sortedBy { it.position }
                .mapIndexed { index, drill -> drill.copy(id = 0, date = date, position = index) }
            if (drills.isEmpty() && source.assignedTraineeIds.isEmpty()) return@mapNotNull null

            val target = planRepository.getDay(date)
            val hasMarks = target.excusedTraineeIds.isNotEmpty() ||
                trainingRepository.observeTrainedTraineeIds(date).first().isNotEmpty()
            if (hasMarks) return@mapNotNull null

            DayCopy(
                plan = DayPlan(date, drills, source.assignedTraineeIds),
                targetHasPlan = target.drills.isNotEmpty() || target.assignedTraineeIds.isNotEmpty(),
            )
        }
    }

    private companion object {
        const val DAYS_IN_WEEK = 7L
    }
}
