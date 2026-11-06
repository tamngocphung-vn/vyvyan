package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.TrainingRecord
import java.time.LocalDate

private const val MINUTES_PER_HOUR = 60

/** Earned by total training time. [hoursNeeded] 0 means a first session, even one with no minutes set. */
enum class Badge(val hoursNeeded: Int) {
    FirstServe(0),
    CourtExplorer(20),
    ShuttleHunter(50),
    RallyRanger(100),
    CourtConqueror(200),
    ShuttleDemon(300),
}

data class EarnedBadge(val badge: Badge, val earnedOn: LocalDate)

/**
 * Worked out from the session snapshots rather than stored, like streaks, so unticking a session that a
 * badge depended on takes the badge away again. Each badge's date is the session that reached its hours.
 */
fun earnedBadges(records: List<TrainingRecord>): List<EarnedBadge> {
    val sessions = records.sortedBy { it.date }
    return Badge.entries.mapNotNull { badge ->
        var minutes = 0
        sessions
            .firstOrNull { session ->
                minutes += session.totalMinutes
                minutes >= badge.hoursNeeded * MINUTES_PER_HOUR
            }
            ?.let { EarnedBadge(badge, it.date) }
    }
}
