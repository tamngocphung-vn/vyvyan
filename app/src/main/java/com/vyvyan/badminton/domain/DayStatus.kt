package com.vyvyan.badminton.domain

import java.time.LocalDate

/** How an assigned day shows on a trainee's streak calendar. */
enum class DayStatus { Trained, Excused, Missed, Scheduled }

/**
 * The status of every day the trainee was assigned or trained. Today's unmarked assignment is still
 * Scheduled: it counts as Missed only once the day is over, matching [StreakCalculator].
 */
fun dayStatuses(
    assigned: Collection<LocalDate>,
    trained: Collection<LocalDate>,
    excused: Collection<LocalDate>,
    today: LocalDate,
): Map<LocalDate, DayStatus> {
    val trainedSet = trained.toSet()
    val excusedSet = excused.toSet()
    return (assigned + trained).associateWith { date ->
        when {
            date in trainedSet -> DayStatus.Trained
            date in excusedSet -> DayStatus.Excused
            date.isBefore(today) -> DayStatus.Missed
            else -> DayStatus.Scheduled
        }
    }
}
