package com.vyvyan.badminton.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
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
 * Used by the main Calendar and (later) the trainee's streak calendar.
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
