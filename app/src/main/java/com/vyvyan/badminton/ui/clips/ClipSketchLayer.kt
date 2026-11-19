package com.vyvyan.badminton.ui.clips

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.clampToVideo
import com.vyvyan.badminton.domain.degrees
import com.vyvyan.badminton.domain.model.Sketch
import com.vyvyan.badminton.domain.model.VideoPoint
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** What a touch on the paused video draws. */
enum class SketchTool(@param:DrawableRes val icon: Int, @param:StringRes val label: Int, @param:StringRes val hint: Int) {
    Pen(R.drawable.ic_sketch_pen, R.string.clip_sketch_pen, R.string.clip_hint_pen),
    Arrow(R.drawable.ic_arrow_tool, R.string.clip_sketch_arrow, R.string.clip_hint_arrow),
    Circle(R.drawable.ic_sketch_circle, R.string.clip_sketch_circle, R.string.clip_hint_circle),
    Angle(R.drawable.ic_sketch_angle, R.string.clip_sketch_angle, R.string.clip_hint_angle),
}

/**
 * Marks show on any video, so they're one bright yellow with a dark edge rather than theme colours. The angle's
 * label is white on a dark pill.
 */
private val InkColor = Color(0xFFFFD54F)
private val InkEdge = Color(0x99000000)
private val LabelBackground = Color(0xCC000000)

private val GrabRadius = 24.dp
private val MinMarkLength = 12.dp

/**
 * The marks on the paused frame, laid exactly over the video picture (its [aspect] is width / height). With a [tool]
 * a touch draws; with none the marks are only shown. [frameKey] changes when the frame does, dropping a half-tapped
 * angle.
 */
@Composable
fun ClipSketchLayer(
    sketches: List<Sketch>,
    tool: SketchTool?,
    aspect: Float,
    frameKey: Any,
    onAdd: (Sketch) -> Unit,
    onReplace: (Int, Sketch) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by rememberUpdatedState(sketches)
    val add by rememberUpdatedState(onAdd)
    val replace by rememberUpdatedState(onReplace)
    /** The mark being drawn, shown until it's saved. */
    var draft by remember { mutableStateOf<Sketch?>(null) }
    /** An angle point being dragged: which sketch, and how it looks now. */
    var moving by remember { mutableStateOf<Pair<Int, Sketch.Angle>?>(null) }
    var angleTaps by remember(tool, frameKey) { mutableStateOf(emptyList<VideoPoint>()) }

    val measurer = rememberTextMeasurer()
    val resources = LocalResources.current
    val description = remember(sketches, aspect, resources) {
        val angles = sketches.filterIsInstance<Sketch.Angle>().mapNotNull { it.degrees(aspect) }
        (
            listOf(resources.getQuantityString(R.plurals.clip_drawing_description, sketches.size, sketches.size)) +
                angles.map { resources.getString(R.string.clip_angle_description, it) }
            ).joinToString(", ")
    }

    val input = if (tool == null) {
        Modifier
    } else {
        Modifier.pointerInput(tool, frameKey) {
            fun Offset.toVideo() = VideoPoint(x / size.width, y / size.height).clampToVideo()
            val grab = GrabRadius.toPx()
            val minLength = MinMarkLength.toPx()
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                val start = down.position
                // With the angle tool, a touch on an angle's point drags that point.
                val grabbed = if (tool == SketchTool.Angle) findAnglePoint(current, start, size, grab) else null
                var last = start
                val penPoints = mutableListOf(start.toVideo())
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    change.consume()
                    last = change.position
                    when {
                        grabbed != null -> {
                            val (index, point) = grabbed
                            val angle = current.getOrNull(index) as? Sketch.Angle ?: break
                            moving = index to angle.withPoint(point, last.toVideo())
                        }
                        tool == SketchTool.Pen -> {
                            penPoints += last.toVideo()
                            draft = Sketch.Pen(penPoints.toList())
                        }
                        tool == SketchTool.Arrow -> draft = Sketch.Arrow(start.toVideo(), last.toVideo())
                        tool == SketchTool.Circle -> draft = Sketch.Circle(start.toVideo(), last.toVideo())
                        else -> Unit
                    }
                }
                val length = (last - start).getDistance()
                when {
                    grabbed != null -> moving?.let { (index, angle) -> replace(index, angle) }
                    tool == SketchTool.Angle -> if (length < viewConfiguration.touchSlop) {
                        val taps = angleTaps + start.toVideo()
                        if (taps.size == 3) {
                            add(Sketch.Angle(taps[0], taps[1], taps[2]))
                            angleTaps = emptyList()
                        } else {
                            angleTaps = taps
                        }
                    }
                    tool == SketchTool.Pen -> if (penPoints.size >= 2 && length >= 1f) add(Sketch.Pen(penPoints.toList()))
                    else -> if (length >= minLength) draft?.let(add)
                }
                draft = null
                moving = null
            }
        }
    }

    Canvas(modifier.then(input).semantics { if (sketches.isNotEmpty()) contentDescription = description }) {
        val shown = sketches.mapIndexed { index, sketch -> moving?.takeIf { it.first == index }?.second ?: sketch } + listOfNotNull(draft)
        shown.forEach { drawSketch(it, aspect, measurer, showHandles = tool == SketchTool.Angle) }
        if (angleTaps.isNotEmpty()) {
            val points = angleTaps.map { it.toOffset(size) }
            points.zipWithNext().forEach { (a, b) -> inkLine(a, b) }
            points.forEach { dot(it) }
        }
    }
}

/** The index of the angle and which of its points (0 start, 1 joint, 2 end) is under [touch], closest first. */
private fun findAnglePoint(sketches: List<Sketch>, touch: Offset, size: IntSize, radius: Float): Pair<Int, Int>? {
    val area = Size(size.width.toFloat(), size.height.toFloat())
    return sketches.withIndex()
        .filter { it.value is Sketch.Angle }
        .flatMap { (index, sketch) ->
            val angle = sketch as Sketch.Angle
            listOf(angle.start, angle.joint, angle.end).mapIndexed { point, p -> Triple(index, point, (p.toOffset(area) - touch).getDistance()) }
        }
        .filter { it.third <= radius }
        .minByOrNull { it.third }
        ?.let { it.first to it.second }
}

private fun Sketch.Angle.withPoint(point: Int, to: VideoPoint) = when (point) {
    0 -> copy(start = to)
    1 -> copy(joint = to)
    else -> copy(end = to)
}

private fun VideoPoint.toOffset(size: Size) = Offset(x * size.width, y * size.height)
private fun VideoPoint.toOffset(size: IntSize) = Offset(x * size.width, y * size.height)

private fun DrawScope.inkLine(a: Offset, b: Offset) {
    drawLine(InkEdge, a, b, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
    drawLine(InkColor, a, b, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
}

private fun DrawScope.dot(at: Offset) {
    drawCircle(InkEdge, radius = 6.dp.toPx(), center = at)
    drawCircle(InkColor, radius = 4.5.dp.toPx(), center = at)
}

private fun DrawScope.drawSketch(
    sketch: Sketch,
    aspect: Float,
    measurer: androidx.compose.ui.text.TextMeasurer,
    showHandles: Boolean,
) {
    when (sketch) {
        is Sketch.Pen -> {
            val path = Path().apply {
                val points = sketch.points.map { it.toOffset(size) }
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(path, InkEdge, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, InkColor, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        is Sketch.Arrow -> {
            val from = sketch.from.toOffset(size)
            val to = sketch.to.toOffset(size)
            inkLine(from, to)
            val heading = atan2(to.y - from.y, to.x - from.x)
            val head = 14.dp.toPx()
            listOf(heading + 2.6f, heading - 2.6f).forEach { side ->
                inkLine(to, Offset(to.x + head * cos(side), to.y + head * sin(side)))
            }
        }
        is Sketch.Circle -> {
            val center = sketch.center.toOffset(size)
            val edge = sketch.edge.toOffset(size)
            val radius = hypot(edge.x - center.x, edge.y - center.y)
            drawCircle(InkEdge, radius, center, style = Stroke(5.dp.toPx()))
            drawCircle(InkColor, radius, center, style = Stroke(3.dp.toPx()))
        }
        is Sketch.Angle -> {
            val start = sketch.start.toOffset(size)
            val joint = sketch.joint.toOffset(size)
            val end = sketch.end.toOffset(size)
            inkLine(joint, start)
            inkLine(joint, end)
            if (showHandles) listOf(start, joint, end).forEach { dot(it) } else dot(joint)
            sketch.degrees(aspect)?.let { degrees -> angleLabel("$degrees°", joint, start, end, measurer) }
        }
    }
}

/** The degrees in a dark pill, set off from the joint on the outside of the angle so it doesn't cover the lines. */
private fun DrawScope.angleLabel(text: String, joint: Offset, start: Offset, end: Offset, measurer: androidx.compose.ui.text.TextMeasurer) {
    fun unit(v: Offset) = v.getDistance().let { if (it < 1f) Offset.Zero else v / it }
    val inside = unit(unit(start - joint) + unit(end - joint))
    val away = if (inside == Offset.Zero) Offset(0f, -1f) else -inside
    val layout = measurer.measure(text, TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold))
    val pad = 6.dp.toPx()
    val box = Size(layout.size.width + pad * 2, layout.size.height + pad)
    val centre = joint + away * 30.dp.toPx()
    val topLeft = Offset(
        (centre.x - box.width / 2).coerceIn(0f, (size.width - box.width).coerceAtLeast(0f)),
        (centre.y - box.height / 2).coerceIn(0f, (size.height - box.height).coerceAtLeast(0f)),
    )
    drawRoundRect(LabelBackground, topLeft, box, CornerRadius(box.height / 2))
    drawText(layout, topLeft = topLeft + Offset(pad, pad / 2))
}
