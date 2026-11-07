package com.vyvyan.badminton.ui.profile

import androidx.annotation.DrawableRes
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.Badge
import com.vyvyan.badminton.domain.DayStatus
import com.vyvyan.badminton.domain.EarnedBadge
import com.vyvyan.badminton.domain.Streaks
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.Hand
import com.vyvyan.badminton.domain.model.Level
import com.vyvyan.badminton.domain.model.RecordDrill
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.domain.model.TrainingRecord
import com.vyvyan.badminton.domain.trainingProgress
import com.vyvyan.badminton.ui.components.AvatarPickerSheet
import com.vyvyan.badminton.ui.components.DayNumber
import com.vyvyan.badminton.ui.components.MonthBar
import com.vyvyan.badminton.ui.components.MonthGrid
import com.vyvyan.badminton.ui.components.StickerAvatar
import com.vyvyan.badminton.ui.components.Stickers
import com.vyvyan.badminton.ui.components.SwipeableMonth
import com.vyvyan.badminton.ui.components.TrainerAvatar
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.components.currentLocale
import com.vyvyan.badminton.ui.components.weekdayDateText
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import com.vyvyan.badminton.ui.trainees.labelRes
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// Fits six weeks of day cells. Fixed, so the page doesn't jump when the month changes.
private val StreakCalendarHeight = 320.dp

@Composable
fun ProfileRoute(
    onBack: () -> Unit,
    onEdit: (traineeId: Long) -> Unit,
    onOpenClip: (clipId: Long) -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.isGone) { if (uiState.isGone) onBack() }
    // The system picker needs no storage permission, and shows only what the coach chooses.
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.clipPicked(it.toString()) }
    }
    ProfileScreen(
        uiState = uiState,
        actions = ProfileActions(
            onBack = onBack,
            onEdit = onEdit,
            onSetAvatar = viewModel::setAvatar,
            onSetCoachNote = viewModel::setCoachNote,
            onPreviousMonth = viewModel::showPreviousMonth,
            onNextMonth = viewModel::showNextMonth,
            onToday = viewModel::showToday,
            onPickClip = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
            onAddClip = viewModel::addClip,
            onCancelAddClip = viewModel::cancelAddClip,
            onOpenClip = onOpenClip,
        ),
    )
}

/** Grouped so the screen signature stays readable. */
data class ProfileActions(
    val onBack: () -> Unit = {},
    val onEdit: (traineeId: Long) -> Unit = {},
    val onSetAvatar: (String) -> Unit = {},
    val onSetCoachNote: (String) -> Unit = {},
    val onPreviousMonth: () -> Unit = {},
    val onNextMonth: () -> Unit = {},
    val onToday: () -> Unit = {},
    val onPickClip: () -> Unit = {},
    val onAddClip: (ClipShot, LocalDate) -> Unit = { _, _ -> },
    val onCancelAddClip: () -> Unit = {},
    val onOpenClip: (clipId: Long) -> Unit = {},
)

/**
 * The trainee's own progress view, so the content stays free of trainer-only tools. The edit button in
 * the top bar and editing the coach's note are the exceptions, and both are easy to hide when the
 * trainee role arrives.
 */
@Composable
fun ProfileScreen(uiState: ProfileUiState, actions: ProfileActions, modifier: Modifier = Modifier) {
    var pickingAvatar by rememberSaveable { mutableStateOf(false) }
    var editingNote by rememberSaveable { mutableStateOf(false) }
    val trainee = uiState.trainee

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            VyvyanTopBar(
                title = stringResource(R.string.profile_title),
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (trainee != null) {
                        IconButton(onClick = { actions.onEdit(trainee.id) }) {
                            Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.profile_edit, trainee.name))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (trainee == null) return@Scaffold
        LazyColumn(
            modifier = Modifier.padding(innerPadding).fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "card") { TraineeCard(trainee, uiState) { pickingAvatar = true } }

            uiState.nextSession?.let { date -> item(key = "next-session") { NextSessionCard(date, uiState.today) } }

            item(key = "note") { CoachNoteCard(trainee.coachNote) { editingNote = true } }

            item(key = "progress-header") { SectionTitle(stringResource(R.string.profile_section_progress)) }
            item(key = "progress-hours") { HoursCard(uiState.progress, uiState.totalSessions) }
            if (uiState.progress.skills.isNotEmpty()) {
                item(key = "progress-skills-header") { SectionTitle(stringResource(R.string.profile_section_skills)) }
                item(key = "progress-skills") { SkillHoursCard(uiState.progress) }
            }

            item(key = "calendar") { StreakCalendar(trainee.avatarKey, uiState, actions) }

            item(key = "year-header") { SectionTitle(stringResource(R.string.profile_section_year)) }
            item(key = "year") { YearActivityCard(uiState.trainedMinutes, uiState.today, uiState.firstDayOfWeek) }

            item(key = "clips-header") { ClipsHeader(uiState, actions.onPickClip) }
            items(uiState.clips, key = { "clip-${it.id}" }) { clip -> ClipRow(clip) { actions.onOpenClip(clip.id) } }

            item(key = "history-header") { SectionTitle(stringResource(R.string.profile_section_history)) }
            if (uiState.history.isEmpty()) {
                item(key = "history-empty") {
                    Text(
                        text = stringResource(R.string.profile_no_history),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            items(uiState.history, key = { "record-${it.date}" }) { HistoryRow(it) }
        }
    }

    if (pickingAvatar && trainee != null) {
        AvatarPickerSheet(
            title = stringResource(R.string.trainee_avatar_picker_title),
            selectedKey = trainee.avatarKey,
            onPick = {
                actions.onSetAvatar(it)
                pickingAvatar = false
            },
            onDismiss = { pickingAvatar = false },
        )
    }

    if (uiState.clipToAdd != null) {
        AddClipSheet(uiState.today, onAdd = actions.onAddClip, onDismiss = actions.onCancelAddClip)
    }

    if (editingNote && trainee != null) {
        CoachNoteSheet(trainee) {
            actions.onSetCoachNote(it)
            editingNote = false
        }
    }
}

/** Shown only when the coach has assigned the trainee to a day that's still to come. */
@Composable
private fun NextSessionCard(date: LocalDate, today: LocalDate) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Icon(painterResource(R.drawable.ic_calendar), contentDescription = null)
            Text(
                text = if (date == today) {
                    stringResource(R.string.profile_next_session_today)
                } else {
                    stringResource(R.string.profile_next_session, weekdayDateText(date, showYear = date.year != today.year))
                },
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}

/** Dragonite "says" the note. With no note yet, the card invites the coach to write one. */
@Composable
private fun CoachNoteCard(note: String?, onClick: () -> Unit) {
    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TrainerAvatar(size = 40.dp, decorative = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.profile_coach_note), style = MaterialTheme.typography.titleSmall)
                Text(
                    text = note ?: stringResource(R.string.profile_coach_note_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (note == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/**
 * Closing the sheet in any way saves the text, so tapping outside by accident can't lose a long note.
 * To remove a note, clear the text.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CoachNoteSheet(trainee: Trainee, onClose: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(trainee.coachNote.orEmpty()) }
    ModalBottomSheet(
        onDismissRequest = { onClose(text) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).imePadding(),
        ) {
            Text(
                text = stringResource(R.string.profile_coach_note_title, trainee.name),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.profile_coach_note_hint)) },
                minLines = 5,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = { onClose(text) }, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.action_done))
            }
        }
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp).semantics { heading() },
    )
}

/** Sticker and details on top, stats below. */
@Composable
private fun TraineeCard(trainee: Trainee, uiState: ProfileUiState, onChangeAvatar: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    OutlinedCard(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ChangeableAvatar(trainee, onChangeAvatar)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(trainee.name, style = MaterialTheme.typography.headlineSmall)
                    trainee.nickname?.let {
                        Text("“$it”", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            text = stringResource(trainee.level.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = listOfNotNull(
                            stringResource(if (trainee.dominantHand == Hand.Left) R.string.profile_left_handed else R.string.profile_right_handed),
                            trainee.birthYear?.let { stringResource(R.string.trainee_born, it) },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StreakTile(uiState.streaks.current, R.string.profile_stat_current_streak, R.drawable.ic_streak, colors.primary, Modifier.weight(1f))
                StreakTile(uiState.streaks.best, R.string.profile_stat_best_streak, R.drawable.ic_trophy, colors.tertiary, Modifier.weight(1f))
            }
            BadgeRow(uiState.badges)
        }
    }
}

/** Tapping the sticker changes it. The small pencil hints that it can be tapped. */
@Composable
private fun ChangeableAvatar(trainee: Trainee, onClick: () -> Unit) {
    Box {
        StickerAvatar(
            sticker = Stickers.fromKey(trainee.avatarKey),
            size = 96.dp,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.trainee_change_avatar), onClick = onClick),
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.BottomEnd).size(28.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_edit),
                contentDescription = null,
                modifier = Modifier.wrapContentSize(Alignment.Center).size(16.dp),
            )
        }
    }
}

/** A streak counts assigned sessions, so days without a session don't break it. */
@Composable
private fun StreakTile(value: Int, @StringRes labelRes: Int, @DrawableRes iconRes: Int, iconTint: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxHeight().semantics(mergeDescendants = true) {},
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(iconRes), contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
                Text(pluralStringResource(R.plurals.profile_streak_sessions, value, value), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun StreakCalendar(avatarKey: String, uiState: ProfileUiState, actions: ProfileActions) {
    Column {
        SectionTitle(stringResource(R.string.profile_section_calendar))
        MonthBar(
            month = uiState.month,
            isCurrentMonth = uiState.month == YearMonth.from(uiState.today),
            onPreviousMonth = actions.onPreviousMonth,
            onNextMonth = actions.onNextMonth,
            onToday = actions.onToday,
        )
        SwipeableMonth(
            month = uiState.month,
            onPreviousMonth = actions.onPreviousMonth,
            onNextMonth = actions.onNextMonth,
            modifier = Modifier.height(StreakCalendarHeight),
        ) { month ->
            MonthGrid(month = month, firstDayOfWeek = uiState.firstDayOfWeek, modifier = Modifier.fillMaxSize()) { date ->
                StreakDayCell(date, uiState.days[date], avatarKey, inMonth = YearMonth.from(date) == month, today = uiState.today)
            }
        }
        Legend(avatarKey)
    }
}

@Composable
private fun StreakDayCell(date: LocalDate, status: DayStatus?, avatarKey: String, inMonth: Boolean, today: LocalDate) {
    val isToday = date == today
    // Screen readers visit only the days that say something: this month's marked days and today.
    val description = if (inMonth && (status != null || isToday)) dayDescription(date, isToday, status) else null
    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            // A light gold wash: the day number must stay readable on it in both themes.
            .background(if (status == DayStatus.Trained) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f) else Color.Transparent)
            .clearAndSetSemantics { description?.let { contentDescription = it } }
            .alpha(if (inMonth) 1f else 0.4f)
            .padding(3.dp),
    ) {
        DayNumber(date.dayOfMonth, isToday)
        status?.let { DayMark(it, avatarKey, Modifier.align(Alignment.BottomEnd), stickerSize = 32.dp) }
    }
}

/** Each status has its own shape, so colour is never the only difference. Missed stays small and quiet. */
@Composable
private fun DayMark(status: DayStatus, avatarKey: String, modifier: Modifier = Modifier, stickerSize: Dp = 20.dp) {
    val colors = MaterialTheme.colorScheme
    when (status) {
        DayStatus.Trained -> StickerAvatar(Stickers.fromKey(avatarKey), modifier.rotate(-8f), size = stickerSize, decorative = true)
        DayStatus.Scheduled -> Box(modifier.padding(2.dp).size(16.dp).border(2.dp, colors.secondary, CircleShape))
        DayStatus.Missed -> Box(modifier.padding(6.dp).size(8.dp).background(colors.outline, CircleShape))
        DayStatus.Excused -> Box(modifier.padding(horizontal = 3.dp, vertical = 8.dp).size(width = 14.dp, height = 4.dp).background(colors.outline, RoundedCornerShape(2.dp)))
    }
}

/** Decorative for screen readers: each day already says its status. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend(avatarKey: String) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clearAndSetSemantics {},
    ) {
        DayStatus.entries.forEach { status ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DayMark(status, avatarKey)
                Text(
                    text = stringResource(status.labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@get:StringRes
private val DayStatus.labelRes: Int
    get() = when (this) {
        DayStatus.Trained -> R.string.attendance_trained
        DayStatus.Excused -> R.string.attendance_excused
        DayStatus.Missed -> R.string.profile_status_missed
        DayStatus.Scheduled -> R.string.profile_status_scheduled
    }

/** "Today, Tuesday, November 10, 2026. Trained" */
@Composable
private fun dayDescription(date: LocalDate, isToday: Boolean, status: DayStatus?): String {
    val dateText = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(currentLocale()))
    return listOfNotNull(
        if (isToday) "${stringResource(R.string.calendar_today)}, $dateText" else dateText,
        status?.let { stringResource(it.labelRes) },
    ).joinToString(". ")
}

/** Shows the drills as they were when the session was ticked, never the current plan. */
@Composable
private fun HistoryRow(record: TrainingRecord) {
    val drills = record.drills.joinToString(" · ") { it.drillName }
    ListItem(
        headlineContent = {
            Text(record.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(currentLocale())))
        },
        supportingContent = { Text(drills.ifEmpty { stringResource(R.string.profile_no_drills_recorded) }) },
        trailingContent = if (record.totalMinutes > 0) {
            { Text(stringResource(R.string.drill_minutes, record.totalMinutes), style = MaterialTheme.typography.labelLarge) }
        } else {
            null
        },
    )
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@PreviewLightDark
@Composable
private fun ProfileScreenPreview() {
    val today = LocalDate.of(2026, 11, 10)
    val snapshot = listOf(RecordDrill("Clear", DrillCategory.Clear, 15), RecordDrill("Smash", DrillCategory.Smash, 10, 20))
    VyvyanTheme {
        ProfileScreen(
            uiState = ProfileUiState(
                month = YearMonth.from(today),
                today = today,
                firstDayOfWeek = DayOfWeek.SUNDAY,
                isLoading = false,
                trainee = Trainee(
                    1, "Vivian", "Vi", 2017, Level.Beginner, avatarKey = "eevee", createdAt = Instant.EPOCH,
                    coachNote = "Great footwork lately. Keep working on the backhand clear.",
                ),
                streaks = Streaks(current = 2, best = 5),
                totalSessions = 12,
                badges = listOf(EarnedBadge(Badge.FirstServe, today.minusDays(90)), EarnedBadge(Badge.CourtExplorer, today.minusDays(4))),
                progress = trainingProgress(
                    listOf(
                        TrainingRecord(1, 1, today.minusDays(1), Instant.EPOCH, snapshot),
                        TrainingRecord(2, 1, today.minusDays(4), Instant.EPOCH, listOf(RecordDrill("Ladder", DrillCategory.Footwork, 40, otherSkills = setOf(DrillCategory.Fitness)))),
                    ),
                ),
                trainedMinutes = mapOf(today.minusDays(1) to 25, today.minusDays(4) to 40),
                nextSession = today.plusDays(2),
                days = mapOf(
                    today.minusDays(8) to DayStatus.Missed,
                    today.minusDays(6) to DayStatus.Excused,
                    today.minusDays(4) to DayStatus.Trained,
                    today.minusDays(1) to DayStatus.Trained,
                    today.plusDays(2) to DayStatus.Scheduled,
                ),
                history = listOf(
                    TrainingRecord(1, 1, today.minusDays(1), Instant.EPOCH, snapshot),
                    TrainingRecord(2, 1, today.minusDays(4), Instant.EPOCH, emptyList()),
                ),
            ),
            actions = ProfileActions(),
        )
    }
}
