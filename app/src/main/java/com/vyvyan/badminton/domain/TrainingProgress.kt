package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.TrainingRecord
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Year
import java.time.temporal.TemporalAdjusters

data class DrillMinutes(val drillName: String, val minutes: Int)

/** Time on one skill, with the drills that made it up, most time first. */
data class SkillProgress(val skill: DrillCategory, val minutes: Int, val drills: List<DrillMinutes>)

data class TrainingProgress(
    /** Time actually trained. Each drill counts once, however many skills it has. */
    val totalMinutes: Int = 0,
    /** Skills with time, most first. A drill's full time counts for each of its skills. */
    val skills: List<SkillProgress> = emptyList(),
    /** Skills with no time yet: often the ones to plan next. */
    val untrainedSkills: List<DrillCategory> = DrillCategory.entries,
    /** Recorded drills with no minutes set, so they add no time. */
    val drillsWithoutMinutes: Int = 0,
)

/** Works from the session snapshots, so later edits to the calendar or the library never change it. */
fun trainingProgress(records: List<TrainingRecord>): TrainingProgress {
    val drills = records.flatMap { it.drills }
    val timed = drills.filter { (it.durationMin ?: 0) > 0 }
    val skills = DrillCategory.entries
        .map { skill ->
            val onSkill = timed.filter { skill in it.skills }
            SkillProgress(
                skill = skill,
                minutes = onSkill.sumOf { it.durationMin ?: 0 },
                drills = onSkill
                    .groupBy { it.drillName }
                    .map { (name, sessions) -> DrillMinutes(name, sessions.sumOf { it.durationMin ?: 0 }) }
                    .sortedWith(compareByDescending<DrillMinutes> { it.minutes }.thenBy { it.drillName }),
            )
        }
        .sortedByDescending { it.minutes } // stable: ties keep the skills' display order
    return TrainingProgress(
        totalMinutes = timed.sumOf { it.durationMin ?: 0 },
        skills = skills.filter { it.minutes > 0 },
        untrainedSkills = DrillCategory.entries.filter { skill -> timed.none { skill in it.skills } },
        drillsWithoutMinutes = drills.size - timed.size,
    )
}

const val ACTIVITY_LEVELS = 4

/** How strongly a trained day shows on the year grid, from 1 to [ACTIVITY_LEVELS]. Only for trained days. */
fun activityLevel(minutes: Int): Int = (minutes / MINUTES_PER_LEVEL + 1).coerceAtMost(ACTIVITY_LEVELS)

private const val MINUTES_PER_LEVEL = 30

/**
 * The year as columns of whole weeks starting on [firstDayOfWeek]. Each column has 7 entries, with null
 * for days that belong to the previous or next year.
 */
fun yearWeeks(year: Int, firstDayOfWeek: DayOfWeek): List<List<LocalDate?>> {
    val first = Year.of(year).atDay(1)
    val last = Year.of(year).atMonth(12).atEndOfMonth()
    val start = first.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
    return generateSequence(start) { it.plusDays(1) }
        .takeWhile { !it.isAfter(last) || it.dayOfWeek != firstDayOfWeek }
        .map { date -> date.takeIf { it.year == year } }
        .chunked(7)
        .toList()
}
