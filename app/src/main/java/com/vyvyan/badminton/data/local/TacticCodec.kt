package com.vyvyan.badminton.data.local

import com.vyvyan.badminton.domain.model.ArrowKind
import com.vyvyan.badminton.domain.model.CourtArrow
import com.vyvyan.badminton.domain.model.CourtPoint
import com.vyvyan.badminton.domain.model.TacticFrame
import com.vyvyan.badminton.domain.model.TacticPlay

/**
 * Stores a frame's dots and arrows as short text, so a frame is one row: a point is "x,y", points are separated by
 * ";", and an arrow is "Kind:x,y>x,y". Float.toString doesn't depend on the phone's language.
 */
object TacticCodec {
    fun points(points: List<CourtPoint>): String = points.joinToString(";") { point(it) }
    fun points(text: String): List<CourtPoint> = text.parts(";").map(::point)

    fun point(p: CourtPoint): String = "${p.x},${p.y}"
    fun point(text: String): CourtPoint = text.split(",").let { CourtPoint(it[0].toFloat(), it[1].toFloat()) }

    fun arrows(arrows: List<CourtArrow>): String = arrows.joinToString(";") { "${it.kind.name}:${point(it.from)}>${point(it.to)}" }
    fun arrows(text: String): List<CourtArrow> = text.parts(";").map { arrow ->
        val (kind, line) = arrow.split(":", limit = 2)
        val (from, to) = line.split(">")
        CourtArrow(point(from), point(to), ArrowKind.valueOf(kind))
    }

    private fun String.parts(separator: String) = split(separator).filter { it.isNotEmpty() }
}

fun PlayWithFrames.toModel() = TacticPlay(
    id = play.id,
    name = play.name,
    mode = play.mode,
    frames = frames.sortedBy { it.position }.map { it.toModel() },
    updatedAt = play.updatedAt,
)

fun TacticFrameEntity.toModel() = TacticFrame(
    players = TacticCodec.points(players),
    shuttle = TacticCodec.point(shuttle),
    arrows = TacticCodec.arrows(arrows),
    caption = caption,
)

fun TacticFrame.toEntity(playId: Long, position: Int) = TacticFrameEntity(
    playId = playId,
    position = position,
    players = TacticCodec.points(players),
    shuttle = TacticCodec.point(shuttle),
    arrows = TacticCodec.arrows(arrows),
    caption = caption,
)
