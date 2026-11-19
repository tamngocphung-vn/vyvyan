package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.ArrowKind
import com.vyvyan.badminton.domain.model.CourtArrow
import com.vyvyan.badminton.domain.model.CourtPoint
import com.vyvyan.badminton.domain.model.TacticFrame
import com.vyvyan.badminton.domain.model.TacticMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TacticBoardTest {

    @Test
    fun everyFormationHasTheRightPlayersOnTheRightSide() {
        Formation.entries.forEach { formation ->
            val frame = formation.frame()
            val perSide = formation.mode.playersPerSide
            assertEquals(formation.name, perSide * 2, frame.players.size)
            assertTrue(formation.name, frame.players.take(perSide).all { it.y > 0.5f }) // our half, near side
            assertTrue(formation.name, frame.players.drop(perSide).all { it.y < 0.5f })
            assertTrue(formation.name, frame.arrows.isEmpty())
        }
    }

    @Test
    fun formationsBelongToTheirMode() {
        assertEquals(listOf(Formation.SinglesServe, Formation.SinglesBase), Formation.forMode(TacticMode.Singles))
        assertEquals(Formation.DoublesServe, Formation.starting(TacticMode.Doubles))
    }

    @Test
    fun theNextFrameStartsWhereTheArrowsLead() {
        val a = CourtPoint(0.5f, 0.85f)
        val b = CourtPoint(0.5f, 0.62f)
        val frame = TacticFrame(
            players = listOf(a, b, CourtPoint(0.3f, 0.3f), CourtPoint(0.7f, 0.3f)),
            shuttle = CourtPoint(0.5f, 0.88f),
            arrows = listOf(
                CourtArrow(a, CourtPoint(0.4f, 0.7f), ArrowKind.Move),
                CourtArrow(CourtPoint(0.5f, 0.88f), CourtPoint(0.2f, 0.1f), ArrowKind.Shot),
                CourtArrow(CourtPoint(0.52f, 0.84f), CourtPoint(0.9f, 0.6f), ArrowKind.Move), // near A but not on it: older loose arrow
            ),
            caption = "They clear",
        )

        val next = frame.continued()

        assertEquals(listOf(CourtPoint(0.4f, 0.7f), b, frame.players[2], frame.players[3]), next.players)
        assertEquals(CourtPoint(0.2f, 0.1f), next.shuttle)
        assertTrue(next.arrows.isEmpty())
        assertEquals("", next.caption)
    }

    @Test
    fun aShotArrowNotFromTheShuttleLeavesItAlone() {
        val frame = Formation.SinglesBase.frame()
        val next = frame.copy(arrows = listOf(CourtArrow(CourtPoint(0.9f, 0.9f), CourtPoint(0.1f, 0.1f), ArrowKind.Shot))).continued()
        assertEquals(frame.shuttle, next.shuttle)
    }

    @Test
    fun whilePlayingTheShuttleLeavesFirstAndArrowsHide() {
        val arrow = CourtArrow(CourtPoint(0f, 1f), CourtPoint(1f, 0f), ArrowKind.Move)
        val from = TacticFrame(listOf(CourtPoint(0f, 1f), CourtPoint(0f, 0f)), CourtPoint(0f, 0f), listOf(arrow), "first")
        val to = TacticFrame(listOf(CourtPoint(1f, 0f), CourtPoint(0f, 0f)), CourtPoint(1f, 1f), caption = "second")

        val early = from.playedTowards(to, PLAYER_DELAY)
        assertEquals(CourtPoint(0f, 1f), early.players[0]) // players haven't started
        assertTrue(early.shuttle.x > 0f) // the shuttle is on its way
        assertTrue(early.arrows.isEmpty())
        assertEquals("first", early.caption)

        val later = from.playedTowards(to, SHUTTLE_SHARE)
        assertEquals(CourtPoint(1f, 1f), later.shuttle) // arrived
        assertTrue(later.players[0].x in 0f..1f && later.players[0].x > 0f && later.players[0].x < 1f) // still running

        assertEquals(to, from.playedTowards(to, 1f))
    }

    @Test
    fun dotsStayNearTheCourt() {
        assertEquals(CourtPoint(-COURT_MARGIN_X, 1 + COURT_MARGIN_Y), CourtPoint(-3f, 4f).clampToBoard())
        assertEquals(CourtPoint(0.2f, 0.3f), CourtPoint(0.2f, 0.3f).clampToBoard())
    }

    @Test
    fun aNewArrowReplacesOnlyTheOneFromTheSameDot() {
        val loose = CourtArrow(CourtPoint(0.9f, 0.5f), CourtPoint(0.9f, 0.6f), ArrowKind.Move) // from before, on no dot
        val frame = Formation.DoublesAttack.frame().copy(arrows = listOf(loose))
        val a = frame.players[0]
        val shotOne = CourtArrow(frame.shuttle, CourtPoint(0.2f, 0.2f), ArrowKind.Shot)
        val shotTwo = CourtArrow(frame.shuttle, CourtPoint(0.8f, 0.1f), ArrowKind.Shot)
        val run = CourtArrow(a, CourtPoint(0.4f, 0.55f), ArrowKind.Move)

        val result = frame.withArrow(shotOne).withArrow(run).withArrow(shotTwo)

        assertEquals(listOf(loose, run, shotTwo), result.arrows)
    }

    @Test
    fun aDotTakesItsArrowAlong() {
        val frame = Formation.DoublesAttack.frame()
        val a = frame.players[0]
        val run = CourtArrow(a, CourtPoint(0.3f, 0.55f), ArrowKind.Move)
        val shot = CourtArrow(frame.shuttle, CourtPoint(0.2f, 0.2f), ArrowKind.Shot)
        val moved = frame.copy(arrows = listOf(run, shot))
            .withPlayerAt(0, CourtPoint(0.6f, 0.7f))
            .withShuttleAt(CourtPoint(0.8f, 0.9f))

        assertEquals(CourtArrow(CourtPoint(0.6f, 0.7f), CourtPoint(0.3f, 0.55f), ArrowKind.Move), moved.arrows[0])
        assertEquals(CourtArrow(CourtPoint(0.8f, 0.9f), CourtPoint(0.2f, 0.2f), ArrowKind.Shot), moved.arrows[1])

        // Still the dot's arrow: a new one replaces it rather than adding a second.
        val redrawn = moved.withArrow(CourtArrow(CourtPoint(0.6f, 0.7f), CourtPoint(0.9f, 0.6f), ArrowKind.Move))
        assertEquals(2, redrawn.arrows.size)
        assertEquals(CourtPoint(0.9f, 0.6f), redrawn.continued().players[0])
    }
}
