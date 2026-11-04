package com.vyvyan.badminton.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vyvyan.badminton.R
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

/**
 * The dates shown for [month] as whole weeks starting on [firstDayOfWeek], including the leading and
 * trailing days of the neighbouring months. 4 to 6 weeks, depending on the month.
 */
fun monthGridDates(month: YearMonth, firstDayOfWeek: DayOfWeek): List<List<LocalDate>> {
    val start = month.atDay(1).with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
    val lastDayOfWeek = firstDayOfWeek.minus(1)
    val end = month.atEndOfMonth().with(TemporalAdjusters.nextOrSame(lastDayOfWeek))
    return generateSequence(start) { it.plusDays(1) }
        .takeWhile { !it.isAfter(end) }
        .chunked(7)
        .toList()
}

/**
 * Calendar grid in the style of calendar.jpg: weekday header, then one row per week. Rows share the
 * available height. [cell] draws a day's content and is given the full cell, which already has grid lines.
 * Used by the main Calendar and the trainee's streak calendar.
 */
@Composable
fun MonthGrid(
    month: YearMonth,
    firstDayOfWeek: DayOfWeek,
    modifier: Modifier = Modifier,
    cell: @Composable (date: LocalDate) -> Unit,
) {
    val weeks = monthGridDates(month, firstDayOfWeek)
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val locale = currentLocale()
    Column(modifier) {
        // The header is decorative: each cell's own description includes the weekday.
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            weeks.first().forEach { date ->
                Text(
                    text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                )
            }
        }
        weeks.forEach { week ->
            Row(Modifier.weight(1f).fillMaxWidth()) {
                week.forEach { date ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .drawBehind {
                                // Hairlines on the top and end edges; together they form the grid.
                                val stroke = 1.dp.toPx() / 2
                                drawLine(lineColor, Offset(0f, 0f), Offset(size.width, 0f), stroke)
                                drawLine(lineColor, Offset(size.width, 0f), Offset(size.width, size.height), stroke)
                            },
                    ) { cell(date) }
                }
            }
        }
    }
}

/** Month title with previous/next arrows. A "Today" button appears when away from the current month. */
@Composable
fun MonthBar(
    month: YearMonth,
    isCurrentMonth: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit,
) {
    val title = month.format(DateTimeFormatter.ofPattern("LLLL yyyy", currentLocale()))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        IconButton(onClick = onPreviousMonth) {
            Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = stringResource(R.string.calendar_previous_month))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        IconButton(onClick = onNextMonth) {
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = stringResource(R.string.calendar_next_month))
        }
        Box(Modifier.weight(1f))
        if (!isCurrentMonth) {
            OutlinedButton(onClick = onToday, modifier = Modifier.padding(end = 8.dp)) {
                Text(stringResource(R.string.calendar_today))
            }
        }
    }
}

/** Slides between months and changes month on a horizontal swipe. */
@Composable
fun SwipeableMonth(
    month: YearMonth,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (YearMonth) -> Unit,
) {
    val swipeThreshold = with(LocalDensity.current) { 64.dp.toPx() }
    AnimatedContent(
        targetState = month,
        transitionSpec = {
            val forward = targetState > initialState
            slideInHorizontally { width -> if (forward) width else -width } togetherWith
                slideOutHorizontally { width -> if (forward) -width else width }
        },
        label = "month",
        modifier = modifier.pointerInput(Unit) {
            var dragged = 0f
            detectHorizontalDragGestures(
                onDragStart = { dragged = 0f },
                onDragEnd = {
                    when {
                        dragged > swipeThreshold -> onPreviousMonth()
                        dragged < -swipeThreshold -> onNextMonth()
                    }
                },
            ) { _, dragAmount -> dragged += dragAmount }
        },
    ) { content(it) }
}

/** A day cell's number. Today gets a filled circle. */
@Composable
fun DayNumber(dayOfMonth: Int, isToday: Boolean) {
    if (isToday) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) {
            Text(
                text = dayOfMonth.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.wrapContentSize(Alignment.Center),
            )
        }
    } else {
        Text(
            text = dayOfMonth.toString(),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(start = 4.dp, top = 2.dp),
        )
    }
}
