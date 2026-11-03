package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.RecordDrill
import com.vyvyan.badminton.domain.repository.PlanRepository
import com.vyvyan.badminton.domain.repository.TrainingRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

sealed interface MarkTrainedResult {
    data object Success : MarkTrainedResult
    data object FutureDate : MarkTrainedResult
    data object NotAssigned : MarkTrainedResult
}

/**
 * The trainer ticks "Trained" for a trainee on a day. Allowed only for today or past days, and only
 * for trainees assigned to that day. The day's drills are snapshotted into the record, so later
 * calendar or library edits never change the trainee's history.
 */
class MarkTrainedUseCase @Inject constructor(
    private val planRepository: PlanRepository,
    private val trainingRepository: TrainingRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(traineeId: Long, date: LocalDate): MarkTrainedResult {
        if (date.isAfter(LocalDate.now(clock))) return MarkTrainedResult.FutureDate

        val day = planRepository.getDay(date)
        if (traineeId !in day.assignedTraineeIds) return MarkTrainedResult.NotAssigned

        // Ticking twice is harmless, and the first snapshot wins.
        if (trainingRepository.isTrained(traineeId, date)) return MarkTrainedResult.Success

        val snapshot = day.drills.sortedBy { it.position }.map {
            RecordDrill(drillName = it.drillName, category = it.category, durationMin = it.durationMin, reps = it.reps)
        }
        trainingRepository.saveRecord(traineeId, date, clock.instant(), snapshot)
        return MarkTrainedResult.Success
    }
}
