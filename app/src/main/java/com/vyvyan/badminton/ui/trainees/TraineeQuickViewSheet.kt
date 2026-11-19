package com.vyvyan.badminton.ui.trainees

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.RecordDrill
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.domain.model.TrainingRecord
import com.vyvyan.badminton.ui.components.StickerAvatar
import com.vyvyan.badminton.ui.components.Stickers
import com.vyvyan.badminton.ui.components.currentLocale
import com.vyvyan.badminton.ui.theme.VyvyanTheme
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * A quick look at a trainee from the list: the coach's note and the newest session. "Details" opens the trainee
 * card, which keeps the edit button. Sections with nothing to show are left out, except the session line.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TraineeQuickViewSheet(view: TraineeQuickView, onDetails: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        QuickViewContent(view, onDetails)
    }
}

@Composable
private fun QuickViewContent(view: TraineeQuickView, onDetails: () -> Unit) {
    val trainee = view.trainee
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StickerAvatar(Stickers.fromKey(trainee.avatarKey), size = 56.dp, decorative = true)
            Text(trainee.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        }
        trainee.coachNote?.takeIf { it.isNotBlank() }?.let { note ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionLabel(stringResource(R.string.profile_coach_note))
                Text(note, style = MaterialTheme.typography.bodyMedium)
            }
        }
        LastSession(view.lastSession, view.today)
        Button(onClick = onDetails, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.trainees_details)) }
    }
}

@Composable
private fun LastSession(record: TrainingRecord?, today: LocalDate) {
    if (record == null) {
        Text(
            text = stringResource(R.string.trainees_no_sessions),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionLabel(stringResource(R.string.trainees_last_session, shortDateText(record.date, today)))
        if (record.drills.isEmpty()) {
            Text(
                text = stringResource(R.string.profile_no_drills_recorded),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        record.drills.forEach { drill ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(drill.drillName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(
                    text = drill.durationMin?.let { stringResource(R.string.drill_minutes, it) } ?: "—",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

/** "Nov 17", with the year only when it isn't this year, in the language's own order. */
@Composable
private fun shortDateText(date: LocalDate, today: LocalDate): String {
    val locale = currentLocale()
    val skeleton = if (date.year == today.year) "MMMd" else "yMMMd"
    return date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
}

@PreviewLightDark
@Composable
private fun QuickViewPreview() {
    val today = LocalDate.of(2026, 11, 19)
    val vivian = Trainee(1, "Vivian", avatarKey = "eevee", createdAt = Instant.EPOCH, coachNote = "Work on earlier preparation for backhand clear.")
    val session = TrainingRecord(
        1, 1, today.minusDays(2), Instant.EPOCH,
        listOf(RecordDrill("Clear", DrillCategory.Clear, 10), RecordDrill("Drop shot", DrillCategory.Drop, 10), RecordDrill("Footwork", DrillCategory.Footwork)),
    )
    VyvyanTheme { Surface { QuickViewContent(TraineeQuickView(vivian, session, today), onDetails = {}) } }
}
