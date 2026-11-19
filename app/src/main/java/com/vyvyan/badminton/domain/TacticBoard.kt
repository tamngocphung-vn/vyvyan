package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.ArrowKind
import com.vyvyan.badminton.domain.model.CourtArrow
import com.vyvyan.badminton.domain.model.CourtPoint
import com.vyvyan.badminton.domain.model.TacticFrame
import com.vyvyan.badminton.domain.model.TacticMode

/** Standard positions that set every dot at once. Our team is the near side (bottom of the board). */
enum class Formation(val mode: TacticMode) {
    DoublesServe(TacticMode.Doubles),
    DoublesAttack(TacticMode.Doubles),
    DoublesDefence(TacticMode.Doubles),
    SinglesServe(TacticMode.Singles),
    SinglesBase(TacticMode.Singles),
    ;

    /** The dots of this formation, with no arrows and no caption. */
    fun frame(): TacticFrame = when (this) {
        // Our server just behind the short service line, partner behind; the receiver diagonally across.
        DoublesServe -> TacticFrame(
            players = listOf(p(0.56f, 0.68f), p(0.50f, 0.80f), p(0.40f, 0.31f), p(0.62f, 0.20f)),
            shuttle = p(0.67f, 0.67f),
        )
        // We attack front and back; they defend side by side.
        DoublesAttack -> TacticFrame(
            players = listOf(p(0.50f, 0.62f), p(0.50f, 0.85f), p(0.28f, 0.26f), p(0.72f, 0.26f)),
            shuttle = p(0.56f, 0.89f),
        )
        // We defend side by side; they attack front and back.
        DoublesDefence -> TacticFrame(
            players = listOf(p(0.28f, 0.74f), p(0.72f, 0.74f), p(0.50f, 0.38f), p(0.50f, 0.15f)),
            shuttle = p(0.44f, 0.11f),
        )
        SinglesServe -> TacticFrame(
            players = listOf(p(0.56f, 0.68f), p(0.40f, 0.30f)),
            shuttle = p(0.67f, 0.67f),
        )
        // Both players at the base in the middle of their half.
        SinglesBase -> TacticFrame(
            players = listOf(p(0.50f, 0.74f), p(0.50f, 0.26f)),
            shuttle = p(0.50f, 0.10f),
        )
    }

    companion object {
        fun forMode(mode: TacticMode): List<Formation> = entries.filter { it.mode == mode }

        /** A new play, or a switch of mode, starts here. */
        fun starting(mode: TacticMode): Formation = forMode(mode).first()
    }
}

private fun p(x: Float, y: Float) = CourtPoint(x, y)

/** How far a dot may go past the lines, as a share of the court's width and length. */
const val COURT_MARGIN_X = 0.12f
const val COURT_MARGIN_Y = 0.06f

fun CourtPoint.clampToBoard() = CourtPoint(
    x.coerceIn(-COURT_MARGIN_X, 1 + COURT_MARGIN_X),
    y.coerceIn(-COURT_MARGIN_Y, 1 + COURT_MARGIN_Y),
)

/**
 * The dots part way ([t] from 0 to 1) from this frame to [next], for playing a play. Arrows and the caption are
 * this frame's until the move is over.
 */
fun TacticFrame.towards(next: TacticFrame, t: Float): TacticFrame {
    if (t >= 1f) return next
    val players = players.mapIndexed { i, from -> next.players.getOrNull(i)?.let { from.lerp(it, t) } ?: from }
    return copy(players = players, shuttle = shuttle.lerp(next.shuttle, t))
}

private fun CourtPoint.lerp(to: CourtPoint, t: Float) = CourtPoint(x + (to.x - x) * t, y + (to.y - y) * t)

/**
 * The next frame starts where this one's arrows lead: a player with a move arrow starting on them goes to its end,
 * and the shuttle follows a shot arrow from it. No arrows and no caption yet.
 */
fun TacticFrame.continued(): TacticFrame {
    var players = players
    var shuttle = shuttle
    arrows.forEach { arrow ->
        when (arrow.kind) {
            ArrowKind.Move -> {
                val i = players.indexOfClosest(arrow.from)
                if (i >= 0) players = players.toMutableList().also { it[i] = arrow.to }
            }
            ArrowKind.Shot -> if (shuttle.distanceTo(arrow.from) <= ARROW_SNAP) shuttle = arrow.to
        }
    }
    return TacticFrame(players = players, shuttle = shuttle)
}

/**
 * Adds [arrow], replacing the arrow that already starts on the same dot, so each dot has one place to go. Arrows
 * that start on no dot (from before arrows had to) are left alone.
 */
fun TacticFrame.withArrow(arrow: CourtArrow): TacticFrame {
    fun dotOf(a: CourtArrow): Int? = when (a.kind) {
        ArrowKind.Shot -> if (shuttle.distanceTo(a.from) <= ARROW_SNAP) -1 else null
        ArrowKind.Move -> players.indexOfClosest(a.from).takeIf { it >= 0 }
    }
    val dot = dotOf(arrow)
    val kept = if (dot == null) arrows else arrows.filterNot { dotOf(it) == dot }
    return copy(arrows = kept + arrow)
}

/** An arrow drawn this close to a dot (in court widths) starts on it. */
const val ARROW_SNAP = 0.12f

/** The player closest to [point] within [ARROW_SNAP], or -1. */
fun List<CourtPoint>.indexOfClosest(point: CourtPoint): Int {
    val i = indices.minByOrNull { this[it].distanceTo(point) } ?: return -1
    return if (this[i].distanceTo(point) <= ARROW_SNAP) i else -1
}

/** Distance in court widths; the court is 13.4 m long and 6.1 m wide. */
fun CourtPoint.distanceTo(other: CourtPoint): Float {
    val dx = x - other.x
    val dy = (y - other.y) * COURT_LENGTH_IN_WIDTHS
    return kotlin.math.sqrt(dx * dx + dy * dy)
}

const val COURT_LENGTH_IN_WIDTHS = 13.4f / 6.1f
