package com.vyvyan.badminton.domain.model

import java.time.Instant
import java.time.LocalDate

enum class Level { Beginner, Intermediate, Advanced }

enum class Hand { Right, Left }

/**
 * Stored by name in the database: renaming an entry needs a migration. Declaration order is the
 * display order (strokes first, then movement and conditioning).
 */
enum class DrillCategory { Serve, Clear, Drive, Drop, Smash, Net, Defense, Footwork, Fitness, GamePlay }

/** Stored by name in the database: renaming an entry needs a migration. */
enum class DrillFormat { Solo, Doubles }

data class Trainee(
    val id: Long = 0,
    val name: String,
    val nickname: String? = null,
    val birthYear: Int? = null,
    val level: Level = Level.Beginner,
    val dominantHand: Hand = Hand.Right,
    val avatarKey: String,
    val createdAt: Instant,
    /** The coach's free text on what to improve or what's going well. */
    val coachNote: String? = null,
)

/**
 * A drill has at least one skill tag: [category] is the first, shown on planned days and in history,
 * and [otherSkills] holds the rest. [level] and [formats] are optional tags.
 */
data class Drill(
    val id: Long = 0,
    val name: String,
    val category: DrillCategory,
    val defaultDurationMin: Int? = null,
    val defaultReps: Int? = null,
    val description: String? = null,
    val otherSkills: Set<DrillCategory> = emptySet(),
    val level: Level? = null,
    val formats: Set<DrillFormat> = emptySet(),
) {
    val skills: Set<DrillCategory> get() = setOf(category) + otherSkills
}

/** A drill placed on a calendar day. [position] orders drills within the day. */
data class PlannedDrill(
    val id: Long,
    val date: LocalDate,
    val drillId: Long,
    val drillName: String,
    val category: DrillCategory,
    val position: Int,
    val durationMin: Int? = null,
    val reps: Int? = null,
    val notes: String? = null,
    val otherSkills: Set<DrillCategory> = emptySet(),
)

/** Everything planned for one calendar day. [excusedTraineeIds] is a subset of [assignedTraineeIds]. */
data class DayPlan(
    val date: LocalDate,
    val drills: List<PlannedDrill> = emptyList(),
    val assignedTraineeIds: Set<Long> = emptySet(),
    val excusedTraineeIds: Set<Long> = emptySet(),
)

/** A trainee's status for one assigned day. Unmarked on a past day counts as missed. */
enum class Attendance { Unmarked, Trained, Excused }

/** A completed session. [drills] is a snapshot taken when the trainer ticked "Trained". */
data class TrainingRecord(
    val id: Long = 0,
    val traineeId: Long,
    val date: LocalDate,
    val completedAt: Instant,
    val drills: List<RecordDrill>,
) {
    /** Drills without a duration add nothing. */
    val totalMinutes: Int get() = drills.sumOf { it.durationMin ?: 0 }
}

/**
 * [otherSkills] is empty for sessions recorded before DB version 5, which saved only the first skill. [drillId] is
 * the library drill it came from, so the coach can correct its skills later; null when that isn't known.
 */
data class RecordDrill(
    val drillName: String,
    val category: DrillCategory,
    val durationMin: Int? = null,
    val reps: Int? = null,
    val otherSkills: Set<DrillCategory> = emptySet(),
    val drillId: Long? = null,
) {
    val skills: Set<DrillCategory> get() = setOf(category) + otherSkills
}
