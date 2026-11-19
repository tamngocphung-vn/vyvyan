package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.ArrowKind
import com.vyvyan.badminton.domain.model.CourtArrow
import com.vyvyan.badminton.domain.model.CourtPoint
import com.vyvyan.badminton.domain.model.TacticFrame
import com.vyvyan.badminton.domain.model.TacticMode
import kotlin.math.abs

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
 * The board part way through playing the move from this frame to [next], with [progress] from 0 to 1. Like a rally,
 * the shuttle is hit first and flies fast ([SHUTTLE_SHARE] of the move), and the players react a moment later
 * ([PLAYER_DELAY]) and run until the end. Arrows are hidden while things move; the caption stays this frame's.
 */
fun TacticFrame.playedTowards(next: TacticFrame, progress: Float): TacticFrame {
    if (progress >= 1f) return next
    val shuttleT = smooth(progress / SHUTTLE_SHARE)
    val playersT = smooth((progress - PLAYER_DELAY) / (1 - PLAYER_DELAY))
    val players = players.mapIndexed { i, from -> next.players.getOrNull(i)?.let { from.lerp(it, playersT) } ?: from }
    return copy(players = players, shuttle = shuttle.lerp(next.shuttle, shuttleT), arrows = emptyList())
}

/** Share of the move the shuttle takes to arrive. */
const val SHUTTLE_SHARE = 0.55f

/** Share of the move that passes before the players start. */
const val PLAYER_DELAY = 0.2f

/** Eases in and out, for 0..1 (values outside are clamped). */
private fun smooth(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

private fun CourtPoint.lerp(to: CourtPoint, t: Float) = CourtPoint(x + (to.x - x) * t, y + (to.y - y) * t)

/**
 * Arrows belong to the dot they start on: the board starts every arrow exactly on a dot, and moving the dot moves the
 * start of its arrow with it ([withPlayerAt], [withShuttleAt]). An arrow that starts on no dot (drawn before arrows had
 * to start on one) moves nothing.
 */
fun CourtPoint.isOn(dot: CourtPoint): Boolean = abs(x - dot.x) < SAME_SPOT && abs(y - dot.y) < SAME_SPOT

private const val SAME_SPOT = 0.0005f

private fun CourtArrow.isFromPlayer(player: CourtPoint) = kind == ArrowKind.Move && from.isOn(player)
private fun CourtArrow.isFromShuttle(shuttle: CourtPoint) = kind == ArrowKind.Shot && from.isOn(shuttle)

/** Moves player [index] to [to]; its arrow keeps pointing at the same spot. */
fun TacticFrame.withPlayerAt(index: Int, to: CourtPoint): TacticFrame {
    val from = players.getOrNull(index) ?: return this
    return copy(
        players = players.toMutableList().also { it[index] = to },
        arrows = arrows.map { if (it.isFromPlayer(from)) it.copy(from = to) else it },
    )
}

/** Moves the shuttle to [to]; its shot arrow keeps pointing at the same spot. */
fun TacticFrame.withShuttleAt(to: CourtPoint): TacticFrame = copy(
    shuttle = to,
    arrows = arrows.map { if (it.isFromShuttle(shuttle)) it.copy(from = to) else it },
)

/**
 * The next frame starts where this one's arrows lead: each player goes to the end of their run arrow, and the shuttle
 * to the end of its shot arrow. No arrows and no caption yet.
 */
fun TacticFrame.continued(): TacticFrame {
    val players = players.map { player -> arrows.firstOrNull { it.isFromPlayer(player) }?.to ?: player }
    val shuttle = arrows.firstOrNull { it.isFromShuttle(shuttle) }?.to ?: shuttle
    return TacticFrame(players = players, shuttle = shuttle)
}

/** Adds [arrow], replacing the arrow that already starts on the same dot, so each dot has one place to go. */
fun TacticFrame.withArrow(arrow: CourtArrow): TacticFrame =
    copy(arrows = arrows.filterNot { it.kind == arrow.kind && it.from.isOn(arrow.from) } + arrow)

/** The court is 13.4 m long and 6.1 m wide. */
const val COURT_LENGTH_IN_WIDTHS = 13.4f / 6.1f
