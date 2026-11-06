package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.RecordDrill
import com.vyvyan.badminton.domain.model.TrainingRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class BadgesTest {

    private val start = LocalDate.of(2026, 1, 1)

    private fun session(dayOffset: Long, minutes: Int?, otherSkills: Set<DrillCategory> = emptySet()) = TrainingRecord(
        traineeId = 1,
        date = start.plusDays(dayOffset),
        completedAt = Instant.EPOCH,
        drills = listOf(RecordDrill("Clear", DrillCategory.Clear, minutes, otherSkills = otherSkills)),
    )

    private fun badgesFor(vararg sessions: TrainingRecord) = earnedBadges(sessions.toList()).map { it.badge }

    @Test
    fun `no sessions means no badges`() {
        assertTrue(earnedBadges(emptyList()).isEmpty())
    }

    @Test
    fun `a first session earns First Serve even with no minutes`() {
        assertEquals(listOf(Badge.FirstServe), badgesFor(session(0, null)))
    }

    @Test
    fun `a session with no drills still earns First Serve`() {
        val empty = TrainingRecord(traineeId = 1, date = start, completedAt = Instant.EPOCH, drills = emptyList())

        assertEquals(listOf(Badge.FirstServe), badgesFor(empty))
    }

    @Test
    fun `a badge needs its full hours`() {
        assertEquals(listOf(Badge.FirstServe), badgesFor(session(0, 20 * 60 - 1)))
        assertEquals(listOf(Badge.FirstServe, Badge.CourtExplorer), badgesFor(session(0, 20 * 60)))
    }

    @Test
    fun `hours add up across sessions`() {
        assertEquals(listOf(Badge.FirstServe, Badge.CourtExplorer), badgesFor(session(0, 10 * 60), session(1, 10 * 60)))
    }

    @Test
    fun `the milestones are 20, 50, 100, 200 and 300 hours`() {
        val milestones = listOf(
            20 to Badge.CourtExplorer,
            50 to Badge.ShuttleHunter,
            100 to Badge.RallyRanger,
            200 to Badge.CourtConqueror,
            300 to Badge.ShuttleDemon,
        )
        milestones.forEach { (hours, badge) ->
            assertEquals(badge, badgesFor(session(0, hours * 60)).last())
            assertTrue(badge !in badgesFor(session(0, hours * 60 - 1)))
        }
        assertEquals(Badge.entries, badgesFor(session(0, 300 * 60)))
    }

    @Test
    fun `each badge's date is the session that reached its hours, in any input order`() {
        val earned = earnedBadges(listOf(session(5, 10 * 60), session(0, 5 * 60), session(9, 5 * 60)))

        assertEquals(
            listOf(EarnedBadge(Badge.FirstServe, start), EarnedBadge(Badge.CourtExplorer, start.plusDays(9))),
            earned,
        )
    }

    @Test
    fun `a drill with several skills counts its time once`() {
        val twoSkills = session(0, 12 * 60, otherSkills = setOf(DrillCategory.Footwork))

        assertEquals(listOf(Badge.FirstServe), badgesFor(twoSkills))
    }

    @Test
    fun `taking a session away takes back a badge that needed it`() {
        val first = session(0, 10 * 60)
        val second = session(1, 10 * 60)

        assertTrue(Badge.CourtExplorer in badgesFor(first, second))
        assertTrue(Badge.CourtExplorer !in badgesFor(first))
    }
}
