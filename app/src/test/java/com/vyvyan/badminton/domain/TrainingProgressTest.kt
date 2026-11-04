package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.DrillCategory.Clear
import com.vyvyan.badminton.domain.model.DrillCategory.Footwork
import com.vyvyan.badminton.domain.model.DrillCategory.Smash
import com.vyvyan.badminton.domain.model.RecordDrill
import com.vyvyan.badminton.domain.model.TrainingRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

class TrainingProgressTest {

    private val day = LocalDate.of(2026, 11, 10)

    private fun record(vararg drills: RecordDrill) =
        TrainingRecord(traineeId = 1, date = day, completedAt = Instant.EPOCH, drills = drills.toList())

    private fun TrainingProgress.minutesOn(skill: DrillCategory) = skills.firstOrNull { it.skill == skill }?.minutes

    @Test
    fun `no sessions means no time and every skill untrained`() {
        val progress = trainingProgress(emptyList())

        assertEquals(0, progress.totalMinutes)
        assertTrue(progress.skills.isEmpty())
        assertEquals(DrillCategory.entries, progress.untrainedSkills)
    }

    @Test
    fun `time adds up across sessions and the biggest skill comes first`() {
        val progress = trainingProgress(
            listOf(
                record(RecordDrill("Clear", Clear, 20), RecordDrill("Ladder", Footwork, 10)),
                record(RecordDrill("Clear", Clear, 40)),
            ),
        )

        assertEquals(70, progress.totalMinutes)
        assertEquals(listOf(Clear, Footwork), progress.skills.map { it.skill })
        assertEquals(60, progress.minutesOn(Clear))
        assertEquals(10, progress.minutesOn(Footwork))
    }

    @Test
    fun `a drill with several skills adds its full time to each but once to the total`() {
        val progress = trainingProgress(listOf(record(RecordDrill("Jump smash", Smash, 10, otherSkills = setOf(Footwork)))))

        assertEquals(10, progress.minutesOn(Smash))
        assertEquals(10, progress.minutesOn(Footwork))
        assertEquals(10, progress.totalMinutes)
    }

    @Test
    fun `sessions recorded before skills were saved count under their first skill`() {
        val progress = trainingProgress(listOf(record(RecordDrill("Smash", Smash, 10))))

        assertEquals(10, progress.minutesOn(Smash))
        assertNull(progress.minutesOn(Footwork))
    }

    @Test
    fun `each skill lists its drills with the most time first`() {
        val progress = trainingProgress(
            listOf(
                record(RecordDrill("High clear", Clear, 10), RecordDrill("Deep clear", Clear, 30)),
                record(RecordDrill("High clear", Clear, 5)),
            ),
        )

        val drills = progress.skills.single().drills
        assertEquals(listOf(DrillMinutes("Deep clear", 30), DrillMinutes("High clear", 15)), drills)
    }

    @Test
    fun `skills with no time are listed as untrained in display order`() {
        val progress = trainingProgress(listOf(record(RecordDrill("Clear", Clear, 10))))

        assertFalse(Clear in progress.untrainedSkills)
        assertEquals(DrillCategory.entries - Clear, progress.untrainedSkills)
    }

    @Test
    fun `drills with no minutes add no time and are counted`() {
        val progress = trainingProgress(
            listOf(record(RecordDrill("Reps only", Smash, null, 20), RecordDrill("Zero", Clear, 0), RecordDrill("Timed", Footwork, 5))),
        )

        assertEquals(5, progress.totalMinutes)
        assertEquals(2, progress.drillsWithoutMinutes)
        assertEquals(listOf(Footwork), progress.skills.map { it.skill })
        assertTrue(Smash in progress.untrainedSkills)
    }

    @Test
    fun `activity levels step up every half hour and stop at the top`() {
        assertEquals(1, activityLevel(0))
        assertEquals(1, activityLevel(29))
        assertEquals(2, activityLevel(30))
        assertEquals(3, activityLevel(60))
        assertEquals(4, activityLevel(90))
        assertEquals(4, activityLevel(600))
    }

    @Test
    fun `the year grid has every date once in order in full weeks`() {
        listOf(2026, 2028).forEach { year -> // 2028 is a leap year
            val weeks = yearWeeks(year, DayOfWeek.SUNDAY)
            val dates = weeks.flatten().filterNotNull()

            assertTrue(weeks.all { it.size == 7 })
            assertEquals(LocalDate.of(year, 1, 1), dates.first())
            assertEquals(LocalDate.of(year, 12, 31), dates.last())
            assertEquals(dates.first().lengthOfYear(), dates.size)
            assertEquals(dates.sorted(), dates)
        }
    }

    @Test
    fun `the year grid's columns start on the first day of the week`() {
        val weeks = yearWeeks(2026, DayOfWeek.MONDAY) // January 1, 2026 is a Thursday

        assertEquals(listOf(null, null, null), weeks.first().take(3))
        assertEquals(LocalDate.of(2026, 1, 1), weeks.first()[3])
        assertNotNull(weeks[1][0])
        assertEquals(DayOfWeek.MONDAY, weeks[1][0]?.dayOfWeek)
    }
}
