package com.vyvyan.badminton.ui.tactics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.COURT_LENGTH_IN_WIDTHS
import com.vyvyan.badminton.domain.COURT_MARGIN_X
import com.vyvyan.badminton.domain.COURT_MARGIN_Y
import com.vyvyan.badminton.domain.model.ArrowKind
import com.vyvyan.badminton.domain.model.CourtArrow
import com.vyvyan.badminton.domain.model.CourtPoint
import com.vyvyan.badminton.domain.model.TacticFrame
import com.vyvyan.badminton.domain.model.TacticMode
import com.vyvyan.badminton.ui.theme.BoardColors
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Labels on the dots: our team first, then the opponents, in the order of [TacticFrame.players]. */
fun playerLabels(mode: TacticMode): List<String> = when (mode) {
    TacticMode.Singles -> listOf("A", "X")
    TacticMode.Doubles -> listOf("A", "B", "X", "Y")
}

/**
 * The full court with the frame's players, shuttle and arrows, as large as fits. It's upright (our side at the
 * bottom) when the space is taller than wide, and on its side (our side on the left) otherwise. With a [tool] the
 * dots can be dragged and arrows drawn; without one it only shows the frame.
 */
@Composable
fun CourtBoard(
    frame: TacticFrame,
    mode: TacticMode,
    modifier: Modifier = Modifier,
    tool: BoardTool? = null,
    onMovePlayer: (index: Int, to: CourtPoint) -> Unit = { _, _ -> },
    onMoveShuttle: (CourtPoint) -> Unit = {},
    onAddArrow: (from: CourtPoint, to: CourtPoint, kind: ArrowKind) -> Unit = { _, _, _ -> },
) {
    val colors = VyvyanTheme.extraColors.board
    val description = pluralStringResource(R.plurals.tactics_court_description, frame.players.size, frame.players.size)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val sideways = maxWidth > maxHeight
        val geometry = with(density) { CourtGeometry.fit(sideways, maxWidth.toPx(), maxHeight.toPx()) }
        val boardSize = with(density) { Size(geometry.width, geometry.height).let { it.width.toDp() to it.height.toDp() } }
        val pieceRadius = with(density) { (geometry.unit * 0.075f).coerceIn(6.dp.toPx(), 20.dp.toPx()) }
        val touchRadius = with(density) { maxOf(pieceRadius * 1.5f, 24.dp.toPx()) }
        // Smaller than a player's, so a run can still start from the edge of a player holding the shuttle.
        val shuttleTouchRadius = with(density) { maxOf(pieceRadius * 0.9f, 14.dp.toPx()) }
        val labels = playerLabels(mode)
        val textMeasurer = rememberTextMeasurer()

        val currentFrame by rememberUpdatedState(frame)
        val movePlayer by rememberUpdatedState(onMovePlayer)
        val moveShuttle by rememberUpdatedState(onMoveShuttle)
        val addArrow by rememberUpdatedState(onAddArrow)
        var draft by remember { mutableStateOf<DraftArrow?>(null) }

        val gestures = if (tool == null) Modifier else Modifier.pointerInput(tool, geometry) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val f = currentFrame
                val shuttleAt = geometry.toOffset(f.shuttle)
                val playerAt = f.players.map(geometry::toOffset)
                val nearShuttle = (shuttleAt - down.position).getDistance() <= shuttleTouchRadius
                val nearPlayer = playerAt.indices
                    .filter { (playerAt[it] - down.position).getDistance() <= touchRadius }
                    .minByOrNull { (playerAt[it] - down.position).getDistance() }
                when (tool) {
                    BoardTool.Move -> {
                        // The shuttle sits on top, so it wins when both are under the finger.
                        if (!nearShuttle && nearPlayer == null) return@awaitEachGesture
                        down.consume()
                        drag(down.id) { change ->
                            change.consume()
                            val to = geometry.toPoint(change.position)
                            if (nearShuttle) moveShuttle(to) else nearPlayer?.let { movePlayer(it, to) }
                        }
                    }
                    BoardTool.Arrow -> {
                        // Arrows start on a dot, at its centre: from the shuttle it's a shot, from a player a run.
                        // Empty court draws nothing, because an arrow there would move nobody.
                        val (start, kind) = when {
                            nearShuttle -> shuttleAt to ArrowKind.Shot
                            nearPlayer != null -> playerAt[nearPlayer] to ArrowKind.Move
                            else -> return@awaitEachGesture
                        }
                        down.consume()
                        draft = DraftArrow(start, start, kind)
                        val finished = drag(down.id) { change ->
                            change.consume()
                            draft = DraftArrow(start, change.position, kind)
                        }
                        val end = draft?.to
                        draft = null
                        if (finished && end != null && (end - start).getDistance() > touchRadius) {
                            addArrow(geometry.toPoint(start), geometry.toPoint(end), kind)
                        }
                    }
                }
            }
        }

        Box(Modifier.size(boardSize.first, boardSize.second).semantics { contentDescription = description }.then(gestures)) {
            Canvas(Modifier.matchParentSize()) {
                drawCourt(geometry, colors)
                frame.arrows.forEach { drawArrow(geometry.toOffset(it.from), geometry.toOffset(it.to), it.kind, colors, pieceRadius) }
                draft?.let { drawArrow(it.from, it.to, it.kind, colors, pieceRadius) }
                frame.players.forEachIndexed { i, point ->
                    val center = geometry.toOffset(point)
                    val ours = i < mode.playersPerSide
                    drawCircle(if (ours) colors.ourTeam else colors.opponents, pieceRadius, center)
                    drawCircle(colors.line, pieceRadius, center, style = Stroke(pieceRadius * 0.14f))
                }
                drawShuttle(geometry.toOffset(frame.shuttle), pieceRadius * 0.55f, colors)
                // Letters go last, so the shuttle never hides who has it.
                if (pieceRadius >= 10.dp.toPx()) {
                    frame.players.forEachIndexed { i, point ->
                        val label = labels.getOrNull(i) ?: return@forEachIndexed
                        val text = textMeasurer.measure(
                            label,
                            TextStyle(color = colors.onPlayer, fontWeight = FontWeight.Bold, fontSize = pieceRadius.toSp()),
                        )
                        drawText(text, topLeft = geometry.toOffset(point) - Offset(text.size.width / 2f, text.size.height / 2f))
                    }
                }
            }
        }
    }
}

/** The arrow being drawn, before the finger lifts. */
private data class DraftArrow(val from: Offset, val to: Offset, val kind: ArrowKind)

/**
 * Maps court points to pixels. [unit] is the court's width in pixels; the board around it leaves room to stand
 * behind the lines.
 */
private data class CourtGeometry(val sideways: Boolean, val unit: Float) {
    private val length = unit * COURT_LENGTH_IN_WIDTHS
    private val marginAcross = unit * COURT_MARGIN_X
    private val marginAlong = length * COURT_MARGIN_Y
    private val across = unit + 2 * marginAcross
    private val along = length + 2 * marginAlong
    val width = if (sideways) along else across
    val height = if (sideways) across else along

    fun toOffset(p: CourtPoint): Offset =
        if (sideways) Offset(marginAlong + (1 - p.y) * length, marginAcross + p.x * unit)
        else Offset(marginAcross + p.x * unit, marginAlong + p.y * length)

    fun toPoint(o: Offset): CourtPoint =
        if (sideways) CourtPoint((o.y - marginAcross) / unit, 1 - (o.x - marginAlong) / length)
        else CourtPoint((o.x - marginAcross) / unit, (o.y - marginAlong) / length)

    companion object {
        fun fit(sideways: Boolean, maxWidth: Float, maxHeight: Float): CourtGeometry {
            val across = 1 + 2 * COURT_MARGIN_X
            val along = COURT_LENGTH_IN_WIDTHS * (1 + 2 * COURT_MARGIN_Y)
            val unit = if (sideways) minOf(maxWidth / along, maxHeight / across) else minOf(maxWidth / across, maxHeight / along)
            return CourtGeometry(sideways, unit.coerceAtLeast(1f))
        }
    }
}

// Line positions on a real court, as shares of its width (6.1 m) and length (13.4 m).
private const val SINGLES_SIDELINE = 0.46f / 6.1f
private const val SHORT_SERVICE = 1.98f / 13.4f
private const val DOUBLES_LONG_SERVICE = 0.76f / 13.4f

private fun DrawScope.drawCourt(g: CourtGeometry, colors: BoardColors) {
    drawRoundRect(colors.surround, size = size, cornerRadius = CornerRadius(12.dp.toPx()))
    val topLeft = g.toOffset(CourtPoint(0f, 0f))
    val bottomRight = g.toOffset(CourtPoint(1f, 1f))
    val left = minOf(topLeft.x, bottomRight.x)
    val top = minOf(topLeft.y, bottomRight.y)
    drawRect(colors.court, Offset(left, top), Size(maxOf(topLeft.x, bottomRight.x) - left, maxOf(topLeft.y, bottomRight.y) - top))
    val thin = 1.5.dp.toPx()
    fun line(a: CourtPoint, b: CourtPoint, width: Float = thin) =
        drawLine(colors.line, g.toOffset(a), g.toOffset(b), width, StrokeCap.Square)
    // Outer lines, then the singles sidelines.
    line(CourtPoint(0f, 0f), CourtPoint(1f, 0f)); line(CourtPoint(0f, 1f), CourtPoint(1f, 1f))
    line(CourtPoint(0f, 0f), CourtPoint(0f, 1f)); line(CourtPoint(1f, 0f), CourtPoint(1f, 1f))
    line(CourtPoint(SINGLES_SIDELINE, 0f), CourtPoint(SINGLES_SIDELINE, 1f))
    line(CourtPoint(1 - SINGLES_SIDELINE, 0f), CourtPoint(1 - SINGLES_SIDELINE, 1f))
    // Short and doubles long service lines on each side, and the centre lines between them and the back.
    for (y in listOf(0.5f - SHORT_SERVICE, 0.5f + SHORT_SERVICE, DOUBLES_LONG_SERVICE, 1 - DOUBLES_LONG_SERVICE)) {
        line(CourtPoint(0f, y), CourtPoint(1f, y))
    }
    line(CourtPoint(0.5f, 0f), CourtPoint(0.5f, 0.5f - SHORT_SERVICE))
    line(CourtPoint(0.5f, 0.5f + SHORT_SERVICE), CourtPoint(0.5f, 1f))
    // The net, a little past the sidelines.
    line(CourtPoint(-0.04f, 0.5f), CourtPoint(1.04f, 0.5f), 3.dp.toPx())
}

private fun DrawScope.drawArrow(from: Offset, to: Offset, kind: ArrowKind, colors: BoardColors, pieceRadius: Float) {
    val length = hypot(to.x - from.x, to.y - from.y)
    if (length < 1f) return
    val color: Color
    val effect: PathEffect?
    if (kind == ArrowKind.Shot) {
        color = colors.shot
        effect = null
    } else {
        color = colors.line
        effect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))
    }
    val angle = atan2(to.y - from.y, to.x - from.x)
    val head = (pieceRadius * 0.9f).coerceAtLeast(8.dp.toPx())
    // The line stops at the base of the head so the tip stays sharp.
    val base = Offset(to.x - cos(angle) * head * 0.8f, to.y - sin(angle) * head * 0.8f)
    drawLine(color, from, base, 2.5.dp.toPx(), StrokeCap.Round, effect)
    val path = Path().apply {
        moveTo(to.x, to.y)
        lineTo(to.x - cos(angle - 0.45f) * head, to.y - sin(angle - 0.45f) * head)
        lineTo(to.x - cos(angle + 0.45f) * head, to.y - sin(angle + 0.45f) * head)
        close()
    }
    drawPath(path, color)
}

/** A cork with a fan of feathers. */
private fun DrawScope.drawShuttle(center: Offset, radius: Float, colors: BoardColors) {
    val feathers = Path().apply {
        moveTo(center.x - radius * 0.7f, center.y)
        lineTo(center.x - radius * 1.5f, center.y - radius * 2.2f)
        lineTo(center.x + radius * 1.5f, center.y - radius * 2.2f)
        lineTo(center.x + radius * 0.7f, center.y)
        close()
    }
    drawPath(feathers, colors.shuttle.copy(alpha = 0.85f))
    drawPath(feathers, colors.shot, style = Stroke(radius * 0.2f))
    drawCircle(colors.shuttle, radius, center)
    drawCircle(colors.shot, radius, center, style = Stroke(radius * 0.25f))
}

/** For previews and tests of arrow drawing. */
internal fun sampleArrows() = listOf(
    CourtArrow(CourtPoint(0.5f, 0.85f), CourtPoint(0.3f, 0.6f), ArrowKind.Move),
    CourtArrow(CourtPoint(0.56f, 0.89f), CourtPoint(0.3f, 0.2f), ArrowKind.Shot),
)
