package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.Attendance
import com.vyvyan.badminton.domain.model.RecordDrill
import com.vyvyan.badminton.domain.repository.PlanRepository
import com.vyvyan.badminton.domain.repository.TrainingRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

sealed interface AttendanceResult {
    data object Success : AttendanceResult
    data object FutureDate : AttendanceResult
    data object NotAssigned : AttendanceResult
}

/**
 * The trainer marks an assigned trainee as Trained, Excused or back to Unmarked for a day.
 * - Trained and Excused are allowed only for today or past days, and only for assigned trainees.
 * - They exclude each other: setting one clears the other.
 * - Trained snapshots the day's drills into the record, so later calendar or library edits never
 *   change the trainee's history. Setting Trained again keeps the first snapshot.
 * - Unmarked is always allowed and removes both.
 */
class SetAttendanceUseCase @Inject constructor(
    private val planRepository: PlanRepository,
    private val trainingRepository: TrainingRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(traineeId: Long, date: LocalDate, attendance: Attendance): AttendanceResult {
        val day = planRepository.getDay(date)
        val assigned = traineeId in day.assignedTraineeIds

        if (attendance == Attendance.Unmarked) {
            trainingRepository.deleteRecord(traineeId, date)
            if (assigned) planRepository.setExcused(traineeId, date, false)
            return AttendanceResult.Success
        }
        if (date.isAfter(LocalDate.now(clock))) return AttendanceResult.FutureDate
        if (!assigned) return AttendanceResult.NotAssigned

        when (attendance) {
            Attendance.Trained -> {
                planRepository.setExcused(traineeId, date, false)
                if (!trainingRepository.isTrained(traineeId, date)) {
                    val snapshot = day.drills.sortedBy { it.position }.map {
                        RecordDrill(drillName = it.drillName, category = it.category, durationMin = it.durationMin, reps = it.reps, otherSkills = it.otherSkills, drillId = it.drillId)
                    }
                    trainingRepository.saveRecord(traineeId, date, clock.instant(), snapshot)
                }
            }
            Attendance.Excused -> {
                trainingRepository.deleteRecord(traineeId, date)
                planRepository.setExcused(traineeId, date, true)
            }
            Attendance.Unmarked -> Unit // handled above
        }
        return AttendanceResult.Success
    }
}
