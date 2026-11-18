package com.vyvyan.badminton.ui.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.SkillProgress
import com.vyvyan.badminton.domain.TrainingProgress
import com.vyvyan.badminton.domain.activityLevel
import com.vyvyan.badminton.domain.yearWeeks
import com.vyvyan.badminton.ui.components.currentLocale
import com.vyvyan.badminton.ui.drills.labelRes
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private const val MINUTES_PER_HOUR = 60
private const val DAYS_IN_WEEK = 7
private const val WEEKS_SHOWN_AFTER_TODAY = 3

private val ActivityCell = 12.dp
private val ActivityGap = 2.dp
private val ActivityStep = ActivityCell + ActivityGap
private val MonthLabelsHeight = 18.dp

/** "45 min", "2 h" or "1 h 30 min". */
@Composable
private fun durationText(minutes: Int): String {
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return when {
        hours == 0 -> stringResource(R.string.drill_minutes, rest)
        rest == 0 -> stringResource(R.string.profile_hours, hours)
        else -> stringResource(R.string.profile_hours_minutes, hours, rest)
    }
}

/**
 * The trainee's most-trained skills get their own colour and the rest share a grey. So here a colour means
 * "most time, second most, third most", not one fixed skill: there are too many skills to tell apart by
 * colour, and each bar is named next to it.
 */
@Composable
private fun rankColor(rank: Int): Color {
    val colors = VyvyanTheme.extraColors
    return colors.chartSeries.getOrElse(rank) { colors.chartOther }
}

/** The section title, with a button that explains how the time is counted. */
@Composable
internal fun TrainingTimeTitle() {
    var explaining by rememberSaveable { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp),
    ) {
        Text(
            text = stringResource(R.string.profile_section_time),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        IconButton(onClick = { explaining = true }) {
            Icon(
                painter = painterResource(R.drawable.ic_info),
                contentDescription = stringResource(R.string.profile_time_info_button),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (explaining) {
        AlertDialog(
            onDismissRequest = { explaining = false },
            title = { Text(stringResource(R.string.profile_section_time)) },
            text = { Text(stringResource(R.string.profile_time_info)) },
            confirmButton = { TextButton(onClick = { explaining = false }) { Text(stringResource(R.string.action_done)) } },
        )
    }
}

/**
 * Total time and sessions on top, then one bar per skill, biggest first and all on one scale, so the gaps show
 * what to plan next. Tapping a skill shows its drills. Skills without time fold into one row.
 */
@Composable
internal fun TrainingTimeCard(progress: TrainingProgress, totalSessions: Int) {
    val longest = progress.skills.maxOfOrNull { it.minutes } ?: 0
    OutlinedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics(mergeDescendants = true) {}) {
                Text(durationText(progress.totalMinutes), style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = pluralStringResource(R.plurals.profile_completed_sessions, totalSessions, totalSessions),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (progress.skills.isEmpty()) SkillNote(stringResource(R.string.profile_no_progress))
            progress.skills.forEachIndexed { rank, skill ->
                key(skill.skill) { SkillRow(skill, rankColor(rank), skill.minutes.toFloat() / longest) }
            }
            if (progress.skills.isNotEmpty() && progress.untrainedSkills.isNotEmpty()) UntrainedRow(progress)
            if (progress.drillsWithoutMinutes > 0) {
                val count = progress.drillsWithoutMinutes
                SkillNote(pluralStringResource(R.plurals.profile_no_minutes, count, count))
            }
        }
    }
}

/** Folded by default, so the skills with time stay the focus. */
@Composable
private fun UntrainedRow(progress: TrainingProgress) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val count = progress.untrainedSkills.size
    ExpandableRow(
        expanded = expanded,
        onToggle = { expanded = !expanded },
        title = {
            Text(
                text = pluralStringResource(R.plurals.profile_untrained_count, count, count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        },
    ) {
        Text(
            text = progress.untrainedSkills.map { stringResource(it.labelRes) }.joinToString(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A row that opens to show [details] below it. Screen readers hear whether it's open. */
@Composable
private fun ExpandableRow(
    expanded: Boolean,
    onToggle: () -> Unit,
    title: @Composable RowScope.() -> Unit,
    below: @Composable () -> Unit = {},
    details: @Composable () -> Unit,
) {
    val state = stringResource(if (expanded) R.string.profile_skill_expanded else R.string.profile_skill_collapsed)
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics(mergeDescendants = true) { stateDescription = state }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            title()
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp).rotate(if (expanded) -90f else 90f),
            )
        }
        below()
        AnimatedVisibility(expanded) { Column(Modifier.padding(top = 4.dp)) { details() } }
    }
}

@Composable
private fun SkillNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

/** Tapping a skill shows the time on each of its drills. */
@Composable
private fun SkillRow(skill: SkillProgress, color: Color, fraction: Float) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    ExpandableRow(
        expanded = expanded,
        onToggle = { expanded = !expanded },
        title = {
            Text(stringResource(skill.skill.labelRes), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(durationText(skill.minutes), style = MaterialTheme.typography.labelLarge)
        },
        below = {
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(track)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(RoundedCornerShape(4.dp)).background(color))
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            skill.drills.forEach { drill ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = drill.drillName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = durationText(drill.minutes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * A square for each day of the year, darker the longer the session. A year is too wide for a phone, so the
 * grid scrolls sideways and opens on the current week. Screen readers get the count in the title instead:
 * the month calendar above says the same day by day.
 */
@Composable
internal fun YearActivityCard(trainedMinutes: Map<LocalDate, Int>, today: LocalDate, firstDayOfWeek: DayOfWeek) {
    val firstYear = minOf(trainedMinutes.keys.minOfOrNull { it.year } ?: today.year, today.year)
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    val sessions = trainedMinutes.keys.count { it.year == year }
    OutlinedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(48.dp)) {
                Text(
                    text = pluralStringResource(R.plurals.profile_year_sessions, sessions, sessions, year),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                if (firstYear < today.year) {
                    IconButton(onClick = { year-- }, enabled = year > firstYear) {
                        Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = stringResource(R.string.profile_previous_year))
                    }
                    IconButton(onClick = { year++ }, enabled = year < today.year) {
                        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = stringResource(R.string.profile_next_year))
                    }
                }
            }
            ActivityGrid(year, trainedMinutes, today, firstDayOfWeek)
            ActivityLegend()
        }
    }
}

@Composable
private fun ActivityGrid(year: Int, trainedMinutes: Map<LocalDate, Int>, today: LocalDate, firstDayOfWeek: DayOfWeek) {
    val weeks = yearWeeks(year, firstDayOfWeek)
    val locale = currentLocale()
    val scroll = rememberScrollState()
    val stepPx = with(LocalDensity.current) { ActivityStep.toPx() }
    LaunchedEffect(year, scroll.maxValue) {
        // A few weeks past today, so the current month's name isn't cut off at the edge.
        val todayWeek = weeks.indexOfFirst { today in it }
        val target = if (todayWeek >= 0) ((todayWeek + WEEKS_SHOWN_AFTER_TODAY) * stepPx).roundToInt() - scroll.viewportSize else scroll.maxValue
        scroll.scrollTo(target.coerceIn(0, scroll.maxValue))
    }
    Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WeekdayLabels(firstDayOfWeek, locale)
        Column(Modifier.horizontalScroll(scroll)) {
            MonthLabels(weeks, locale)
            ActivityCells(weeks, trainedMinutes, today)
        }
    }
}

/** Every second day, so the labels fit the small squares. */
@Composable
private fun WeekdayLabels(firstDayOfWeek: DayOfWeek, locale: Locale) {
    Column(Modifier.padding(top = MonthLabelsHeight)) {
        repeat(DAYS_IN_WEEK) { row ->
            Box(Modifier.height(ActivityStep), contentAlignment = Alignment.CenterStart) {
                if (row % 2 == 1) {
                    Text(
                        text = firstDayOfWeek.plus(row.toLong()).getDisplayName(TextStyle.SHORT, locale),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.wrapContentHeight(unbounded = true),
                    )
                }
            }
        }
    }
}

/** Each month's name sits above the week holding its first day. */
@Composable
private fun MonthLabels(weeks: List<List<LocalDate?>>, locale: Locale) {
    Box(Modifier.width(ActivityStep * weeks.size).height(MonthLabelsHeight)) {
        Month.entries.forEach { month ->
            val column = weeks.indexOfFirst { week -> week.any { it?.month == month && it.dayOfMonth == 1 } }
            Text(
                text = month.getDisplayName(TextStyle.SHORT, locale),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.offset(x = ActivityStep * column),
            )
        }
    }
}

@Composable
private fun ActivityCells(weeks: List<List<LocalDate?>>, trainedMinutes: Map<LocalDate, Int>, today: LocalDate) {
    val levels = VyvyanTheme.extraColors.activityLevels
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val todayOutline = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(ActivityStep * weeks.size, ActivityStep * DAYS_IN_WEEK)) {
        val step = ActivityStep.toPx()
        val cell = Size(ActivityCell.toPx(), ActivityCell.toPx())
        val corner = CornerRadius(2.dp.toPx())
        weeks.forEachIndexed { column, week ->
            week.forEachIndexed { row, date ->
                if (date != null) {
                    val minutes = trainedMinutes[date]
                    val color = when {
                        minutes != null -> levels[activityLevel(minutes) - 1]
                        date.isAfter(today) -> track.copy(alpha = 0.4f)
                        else -> track
                    }
                    val topLeft = Offset(column * step, row * step)
                    drawRoundRect(color, topLeft, cell, corner)
                    if (date == today) drawRoundRect(todayOutline, topLeft, cell, corner, style = Stroke(1.dp.toPx()))
                }
            }
        }
    }
}

@Composable
private fun ActivityLegend() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
    ) {
        LegendLabel(stringResource(R.string.profile_less))
        VyvyanTheme.extraColors.activityLevels.forEach { color ->
            Box(Modifier.size(ActivityCell).background(color, RoundedCornerShape(2.dp)))
        }
        LegendLabel(stringResource(R.string.profile_more))
    }
}

@Composable
private fun LegendLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
