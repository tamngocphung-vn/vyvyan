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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private const val MINUTES_PER_HOUR = 60
private const val RING_START_DEGREES = 135f
private const val RING_SWEEP_DEGREES = 270f
private const val MIN_SLICE_DEGREES = 0.01f // still draws its round ends, as a dot
private const val DAYS_IN_WEEK = 7
private const val WEEKS_SHOWN_AFTER_TODAY = 3

private val RingSize = 148.dp
private val RingStroke = 12.dp
private val SliceGap = 2.dp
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

/** "45 min", or hours with at most one decimal ("12.5 h", "319 h"), short enough for the ring's middle. */
@Composable
private fun shortDurationText(minutes: Int): String {
    if (minutes < MINUTES_PER_HOUR) return stringResource(R.string.drill_minutes, minutes)
    val format = NumberFormat.getNumberInstance(currentLocale()).apply { maximumFractionDigits = 1 }
    return stringResource(R.string.profile_hours_decimal, format.format(minutes.toDouble() / MINUTES_PER_HOUR))
}

/**
 * The trainee's most-trained skills get their own colour and the rest share a grey. So here a colour means
 * "most time, second most, third most", not one fixed skill: there are too many skills to tell apart by
 * colour, and each slice and bar is named next to it.
 */
@Composable
private fun rankColor(rank: Int): Color {
    val colors = VyvyanTheme.extraColors
    return colors.chartSeries.getOrElse(rank) { colors.chartOther }
}

/** Total time in the ring, with the top skills beside it. */
@Composable
internal fun HoursCard(progress: TrainingProgress, totalSessions: Int) {
    val colors = VyvyanTheme.extraColors
    val top = progress.skills.take(colors.chartSeries.size)
    val otherMinutes = progress.skills.drop(top.size).sumOf { it.minutes }
    val slices = buildList {
        top.forEachIndexed { rank, skill -> add(rankColor(rank) to skill.minutes) }
        if (otherMinutes > 0) add(colors.chartOther to otherMinutes)
    }
    OutlinedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(16.dp).semantics(mergeDescendants = true) {},
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (top.isEmpty()) {
                    Text(
                        text = stringResource(R.string.profile_no_progress),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                top.forEachIndexed { rank, skill ->
                    RingLegendRow(rankColor(rank), stringResource(skill.skill.labelRes), skill.minutes)
                }
                if (otherMinutes > 0) RingLegendRow(colors.chartOther, stringResource(R.string.profile_other_skills), otherMinutes)
            }
            Box(contentAlignment = Alignment.Center) {
                HoursRing(slices)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(shortDurationText(progress.totalMinutes), style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = stringResource(R.string.profile_total_time),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = pluralStringResource(R.plurals.profile_streak_sessions, totalSessions, totalSessions),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun RingLegendRow(color: Color, name: String, minutes: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(12.dp).background(color, CircleShape))
        Column {
            Text(name, style = MaterialTheme.typography.labelLarge)
            Text(
                text = durationText(minutes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** An open ring with a gap at the bottom. Slices are sized by each one's share of [slices]. */
@Composable
private fun HoursRing(slices: List<Pair<Color, Int>>) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(Modifier.size(RingSize)) {
        val stroke = RingStroke.toPx()
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(stroke / 2, stroke / 2)
        fun arc(color: Color, start: Float, sweep: Float) = drawArc(
            color = color,
            startAngle = start,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
        arc(track, RING_START_DEGREES, RING_SWEEP_DEGREES)

        // Round ends stick out past a slice, so the slices share what's left after a gap between each pair.
        val radius = arcSize.width / 2
        val gapDegrees = Math.toDegrees(((stroke + SliceGap.toPx()) / radius).toDouble()).toFloat()
        val usable = RING_SWEEP_DEGREES - gapDegrees * (slices.size - 1).coerceAtLeast(0)
        val total = slices.sumOf { it.second }
        var start = RING_START_DEGREES
        slices.forEach { (color, minutes) ->
            val sweep = (usable * minutes / total).coerceAtLeast(MIN_SLICE_DEGREES)
            arc(color, start, sweep)
            start += sweep + gapDegrees
        }
    }
}

/** One bar per skill, biggest first and all on one scale, so the gaps show what to plan next. */
@Composable
internal fun SkillHoursCard(progress: TrainingProgress) {
    val longest = progress.skills.maxOfOrNull { it.minutes } ?: return
    val addsUpToMore = progress.skills.sumOf { it.minutes } > progress.totalMinutes
    OutlinedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(vertical = 8.dp)) {
            progress.skills.forEachIndexed { rank, skill ->
                key(skill.skill) { SkillRow(skill, rankColor(rank), skill.minutes.toFloat() / longest) }
            }
            if (progress.untrainedSkills.isNotEmpty()) {
                val names = progress.untrainedSkills.map { stringResource(it.labelRes) }.joinToString()
                SkillNote(stringResource(R.string.profile_untrained, names), MaterialTheme.colorScheme.onSurface)
            }
            if (addsUpToMore) SkillNote(stringResource(R.string.profile_multi_skill_note))
            if (progress.drillsWithoutMinutes > 0) {
                val count = progress.drillsWithoutMinutes
                SkillNote(pluralStringResource(R.plurals.profile_no_minutes, count, count))
            }
        }
    }
}

@Composable
private fun SkillNote(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = color,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

/** Tapping a skill shows the time on each of its drills. */
@Composable
private fun SkillRow(skill: SkillProgress, color: Color, fraction: Float) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val state = stringResource(if (expanded) R.string.profile_skill_expanded else R.string.profile_skill_collapsed)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clickable(role = Role.Button) { expanded = !expanded }
            .semantics(mergeDescendants = true) { stateDescription = state }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(skill.skill.labelRes), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(durationText(skill.minutes), style = MaterialTheme.typography.labelLarge)
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp).rotate(if (expanded) -90f else 90f),
            )
        }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(track)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(RoundedCornerShape(4.dp)).background(color))
        }
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
