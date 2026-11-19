package com.vyvyan.badminton.domain.model

import java.time.Instant

enum class TacticMode(val playersPerSide: Int) { Singles(1), Doubles(2) }

/**
 * A spot on the full court, seen from our side. [x] runs across, from the left sideline (0) to the right one (1).
 * [y] runs along, from the opponents' back line (0) through the net (0.5) to ours (1). Values a little outside 0..1
 * are allowed, for standing behind a line.
 */
data class CourtPoint(val x: Float, val y: Float)

enum class ArrowKind {
    /** Where a player moves. */
    Move,

    /** Where the shuttle goes. */
    Shot,
}

data class CourtArrow(val from: CourtPoint, val to: CourtPoint, val kind: ArrowKind)

/**
 * One moment of a play. [players] holds our team first, then the opponents: 2 in singles, 4 in doubles.
 */
data class TacticFrame(
    val players: List<CourtPoint>,
    val shuttle: CourtPoint,
    val arrows: List<CourtArrow> = emptyList(),
    /** No longer shown or edited (user, 2026-11-19: the coach explains out loud). Kept so no migration is needed. */
    val caption: String = "",
)

/** A saved tactic: frames shown one after another. Belongs to no trainee. */
data class TacticPlay(
    val id: Long,
    val name: String,
    val mode: TacticMode,
    val frames: List<TacticFrame>,
    val updatedAt: Instant,
)
