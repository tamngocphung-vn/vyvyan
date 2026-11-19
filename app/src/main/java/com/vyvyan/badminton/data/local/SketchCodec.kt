package com.vyvyan.badminton.data.local

import com.vyvyan.badminton.domain.model.ClipDrawing
import com.vyvyan.badminton.domain.model.Sketch
import com.vyvyan.badminton.domain.model.VideoPoint

/**
 * Stores a moment's sketches as short text: sketches are separated by "|", each is "Kind:" and its points, a point is
 * "x,y" and points are separated by ";". For example "Arrow:0.1,0.2;0.3,0.4|Angle:...". Float.toString doesn't
 * depend on the phone's language. A sketch that can't be read (from a newer version, say) is skipped.
 */
object SketchCodec {
    fun encode(sketches: List<Sketch>): String = sketches.joinToString("|") { sketch ->
        val (kind, points) = when (sketch) {
            is Sketch.Pen -> "Pen" to sketch.points
            is Sketch.Arrow -> "Arrow" to listOf(sketch.from, sketch.to)
            is Sketch.Circle -> "Circle" to listOf(sketch.center, sketch.edge)
            is Sketch.Angle -> "Angle" to listOf(sketch.start, sketch.joint, sketch.end)
        }
        "$kind:" + points.joinToString(";") { "${it.x},${it.y}" }
    }

    fun decode(text: String): List<Sketch> = text.split("|").filter { it.isNotEmpty() }.mapNotNull { part ->
        runCatching {
            val (kind, body) = part.split(":", limit = 2)
            val points = body.split(";").filter { it.isNotEmpty() }.map { p ->
                p.split(",").let { VideoPoint(it[0].toFloat(), it[1].toFloat()) }
            }
            when (kind) {
                "Pen" -> Sketch.Pen(points).takeIf { points.size >= 2 }
                "Arrow" -> Sketch.Arrow(points[0], points[1])
                "Circle" -> Sketch.Circle(points[0], points[1])
                "Angle" -> Sketch.Angle(points[0], points[1], points[2])
                else -> null
            }
        }.getOrNull()
    }
}

fun ClipDrawingEntity.toModel() = ClipDrawing(positionMs, SketchCodec.decode(sketches))
