package com.vyvyan.badminton.domain

import java.time.LocalDate

data class Streaks(val current: Int, val best: Int)

/**
 * A streak counts consecutive assigned sessions that were trained:
 * - days without an assignment don't break it,
 * - a past assigned day without a training record breaks it,
 * - today's assignment that isn't ticked yet doesn't break it (the session may not have happened),
 * - an excused day neither counts nor breaks it,
 * - future assignments are ignored.
 */
object StreakCalculator {

    fun calculate(
        assigned: Collection<LocalDate>,
        trained: Collection<LocalDate>,
        today: LocalDate,
        excused: Collection<LocalDate> = emptySet(),
    ): Streaks {
        val trainedSet = trained.toSet()
        val excusedSet = excused.toSet()
        val sessions = (assigned + trained).toSortedSet().filter { !it.isAfter(today) && it !in excusedSet }

        var best = 0
        var run = 0
        for (date in sessions) {
            when {
                date in trainedSet -> run++
                date == today -> Unit // not ticked yet today: neither counts nor breaks
                else -> run = 0
            }
            best = maxOf(best, run)
        }
        return Streaks(current = run, best = best)
    }
}
