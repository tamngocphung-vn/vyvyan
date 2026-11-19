package com.vyvyan.badminton.domain.model

/** A spot on the video picture: [x] from its left edge (0) to its right (1), [y] from its top (0) to its bottom (1). */
data class VideoPoint(val x: Float, val y: Float)

/** One mark the coach drew over a paused frame. */
sealed interface Sketch {
    /** Freehand, like a racket path. */
    data class Pen(val points: List<VideoPoint>) : Sketch

    data class Arrow(val from: VideoPoint, val to: VideoPoint) : Sketch

    /** Drawn from the centre out to [edge]. */
    data class Circle(val center: VideoPoint, val edge: VideoPoint) : Sketch

    /** The angle at [joint] between the lines to [start] and [end], like shoulder, elbow, wrist. */
    data class Angle(val start: VideoPoint, val joint: VideoPoint, val end: VideoPoint) : Sketch
}

/** What the coach drew on one moment (one video frame) of a clip. */
data class ClipDrawing(val positionMs: Long, val sketches: List<Sketch>)
