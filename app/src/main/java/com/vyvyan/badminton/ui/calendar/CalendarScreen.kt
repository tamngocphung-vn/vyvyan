package com.vyvyan.badminton.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vyvyan.badminton.R
import com.vyvyan.badminton.ui.components.DayNumber
import com.vyvyan.badminton.ui.components.MonthBar
import com.vyvyan.badminton.ui.components.MonthGrid
import com.vyvyan.badminton.ui.components.StickerAvatar
import com.vyvyan.badminton.ui.components.Stickers
import com.vyvyan.badminton.ui.components.SwipeableMonth
import com.vyvyan.badminton.ui.components.TrainerAvatar
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.components.currentLocale
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val MAX_DRILL_CHIPS = 2
private const val MAX_AVATARS = 3

/** [onDayClick] is null until Day Detail exists (part 6); cells are then plain, not buttons. */
@Composable
fun CalendarRoute(
    onDayClick: ((LocalDate) -> Unit)?,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    CalendarScreen(
        uiState = uiState,
        onPreviousMonth = viewModel::showPreviousMonth,
        onNextMonth = viewModel::showNextMonth,
        onToday = viewModel::showToday,
        onDayClick = onDayClick,
    )
}

@Composable
fun CalendarScreen(
    uiState: CalendarUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit,
    onDayClick: ((LocalDate) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        VyvyanTopBar(
            title = stringResource(R.string.nav_calendar),
            overline = stringResource(R.string.trainer_greeting),
            actions = { TrainerAvatar(Modifier.padding(end = 12.dp)) },
        )
        MonthBar(
            month = uiState.month,
            isCurrentMonth = uiState.month == YearMonth.from(uiState.today),
            onPreviousMonth = onPreviousMonth,
            onNextMonth = onNextMonth,
            onToday = onToday,
        )

        SwipeableMonth(
            month = uiState.month,
            onPreviousMonth = onPreviousMonth,
            onNextMonth = onNextMonth,
            modifier = Modifier.weight(1f),
        ) { month ->
            MonthGrid(month = month, firstDayOfWeek = uiState.firstDayOfWeek, modifier = Modifier.fillMaxSize()) { date ->
                DayCell(
                    date = date,
                    day = uiState.days[date],
                    inMonth = YearMonth.from(date) == month,
                    today = uiState.today,
                    onClick = onDayClick?.let { { it(date) } },
                )
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    day: CalendarDay?,
    inMonth: Boolean,
    today: LocalDate,
    onClick: (() -> Unit)?,
) {
    val isToday = date == today
    val isPast = date.isBefore(today)
    val drills = day?.drillNames.orEmpty()
    val avatars = day?.traineeAvatarKeys.orEmpty()
    val description = dayDescription(date, isToday, drills, avatars.size)

    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds() // a busy day never spills into the next week
            .background(if (isPast) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .clearAndSetSemantics {
                contentDescription = description
                if (onClick != null) {
                    role = Role.Button
                    onClick { onClick(); true }
                }
            }
            .alpha(if (inMonth) 1f else 0.4f)
            .padding(3.dp),
    ) {
        DayNumber(date.dayOfMonth, isToday)
        drills.take(MAX_DRILL_CHIPS).forEach { DrillChip(it) }
        if (drills.size > MAX_DRILL_CHIPS) MoreLabel(drills.size - MAX_DRILL_CHIPS)
        if (avatars.isNotEmpty()) {
            // Up to 3 stickers; with more, 2 stickers plus "+N" so the row fits a narrow cell.
            val shown = if (avatars.size > MAX_AVATARS) MAX_AVATARS - 1 else avatars.size
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy((-5).dp)) {
                    avatars.take(shown).forEach { StickerAvatar(Stickers.fromKey(it), size = 18.dp, decorative = true) }
                }
                if (avatars.size > shown) MoreLabel(avatars.size - shown)
            }
        }
    }
}

@Composable
private fun DrillChip(name: String) {
    Text(
        text = name,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(4.dp))
            .padding(horizontal = 3.dp, vertical = 1.dp),
    )
}

@Composable
private fun MoreLabel(count: Int, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.calendar_more, count),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.padding(start = 2.dp),
    )
}

/** "Today, Tuesday, November 10, 2026. 2 drills: Smash, Clear. 1 trainee." */
@Composable
private fun dayDescription(date: LocalDate, isToday: Boolean, drills: List<String>, traineeCount: Int): String {
    val parts = buildList {
        val dateText = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(currentLocale()))
        add(if (isToday) "${stringResource(R.string.calendar_today)}, $dateText" else dateText)
        if (drills.isEmpty() && traineeCount == 0) add(stringResource(R.string.calendar_day_nothing))
        if (drills.isNotEmpty()) add(pluralStringResource(R.plurals.calendar_day_drills, drills.size, drills.size, drills.joinToString()))
        if (traineeCount > 0) add(pluralStringResource(R.plurals.calendar_day_trainees, traineeCount, traineeCount))
    }
    return parts.joinToString(". ")
}

@PreviewLightDark
@Composable
private fun CalendarScreenPreview() {
    val today = LocalDate.of(2026, 11, 10)
    val days = listOf(
        CalendarDay(today.minusDays(3), listOf("Clear", "Smash"), listOf("eevee")),
        CalendarDay(today, listOf("Drive", "Drop shot", "Net kill"), listOf("eevee", "raichu", "snorlax", "mimikyu")),
        CalendarDay(today.plusDays(2), listOf("Footwork ladder"), emptyList()),
    ).associateBy { it.date }
    VyvyanTheme {
        Surface {
            CalendarScreen(
                uiState = CalendarUiState(YearMonth.from(today), today, DayOfWeek.SUNDAY, days),
                onPreviousMonth = {}, onNextMonth = {}, onToday = {}, onDayClick = {},
            )
        }
    }
}
