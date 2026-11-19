package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.ClipDrawing
import com.vyvyan.badminton.domain.model.Sketch
import com.vyvyan.badminton.domain.model.VideoPoint
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The drawing for the frame at [positionMs], if any. A frame lasts [toleranceMs] either side (half a frame), because the
 * player's position after a pause can land anywhere inside the frame.
 */
fun List<ClipDrawing>.near(positionMs: Long, toleranceMs: Long): ClipDrawing? =
    filter { abs(it.positionMs - positionMs) <= toleranceMs }.minByOrNull { abs(it.positionMs - positionMs) }

/**
 * The first drawn moment passed while playing from [fromMs] (not counting it, so playing on from a drawing works)
 * up to and including [toMs]. Playback stops there so the coach can explain.
 */
fun List<ClipDrawing>.firstPassed(fromMs: Long, toMs: Long): ClipDrawing? =
    filter { it.positionMs in (fromMs + 1)..toMs }.minByOrNull { it.positionMs }

/**
 * The angle at the joint in whole degrees (0–180), measured on the real picture: [aspect] is the video's width
 * divided by its height, since [VideoPoint] stretches both sides to 0..1. Null when two points are on top of each other.
 */
fun Sketch.Angle.degrees(aspect: Float): Int? {
    val ax = (start.x - joint.x) * aspect
    val ay = start.y - joint.y
    val bx = (end.x - joint.x) * aspect
    val by = end.y - joint.y
    val lengths = sqrt(ax * ax + ay * ay) * sqrt(bx * bx + by * by)
    if (lengths < 1e-6f) return null
    val cos = ((ax * bx + ay * by) / lengths).coerceIn(-1f, 1f)
    return Math.toDegrees(acos(cos).toDouble()).roundToInt()
}

/** Keeps a point on the picture. */
fun VideoPoint.clampToVideo() = VideoPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
