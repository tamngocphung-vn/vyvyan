package com.vyvyan.badminton.ui.technique

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.scale
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.ui.clips.clipDateText
import com.vyvyan.badminton.ui.clips.labelRes
import com.vyvyan.badminton.ui.components.StickerAvatar
import com.vyvyan.badminton.ui.components.Stickers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private const val THUMBNAIL_WIDTH_PX = 192

/** The frame at the marked hit, or the first frame. */
@Composable
internal fun ClipThumbnail(clip: Clip) {
    val bitmap by produceState<Bitmap?>(null, clip.filePath, clip.hitMs) {
        value = withContext(Dispatchers.IO) { frameOf(clip.filePath, clip.hitMs ?: 0) }
    }
    Box(
        Modifier.size(width = 96.dp, height = 54.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        val frame = bitmap
        if (frame != null) {
            Image(frame.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(painterResource(R.drawable.ic_play), contentDescription = null)
        }
    }
}

private fun frameOf(path: String, positionMs: Long): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        retriever.getFrameAtTime(positionMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST)?.let { frame ->
            frame.scale(THUMBNAIL_WIDTH_PX, (THUMBNAIL_WIDTH_PX * frame.height / frame.width).coerceAtLeast(1))
        }
    } catch (_: RuntimeException) {
        null // the platform throws this for files it can't read
    } finally {
        retriever.release()
    }
}

/**
 * Asked after a video is picked. The coach names the trainee and the shot: neither is guessed. A trainee filter
 * that's on chooses the trainee to start with.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AddClipSheet(
    today: LocalDate,
    trainees: List<Trainee>,
    preselectedTraineeId: Long?,
    onAdd: (traineeId: Long, ClipShot, LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    var traineeId by rememberSaveable { mutableStateOf(preselectedTraineeId ?: trainees.singleOrNull()?.id) }
    var shot by rememberSaveable { mutableStateOf(ClipShot.Smash) }
    var dateEpochDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val date = LocalDate.ofEpochDay(dateEpochDay)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.clips_add_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.clips_trainee_label), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                trainees.forEach { trainee ->
                    FilterChip(
                        selected = traineeId == trainee.id,
                        onClick = { traineeId = trainee.id },
                        label = { Text(trainee.name) },
                        leadingIcon = { StickerAvatar(Stickers.fromKey(trainee.avatarKey), size = 24.dp, decorative = true) },
                    )
                }
            }
            Text(stringResource(R.string.clips_shot_label), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClipShot.entries.forEach { option ->
                    FilterChip(selected = shot == option, onClick = { shot = option }, label = { Text(stringResource(option.labelRes)) })
                }
            }
            Text(stringResource(R.string.clips_date_label), style = MaterialTheme.typography.titleSmall)
            OutlinedButton(onClick = { pickingDate = true }) { Text(clipDateText(date)) }
            val chosen = traineeId
            Button(
                onClick = { if (chosen != null) onAdd(chosen, shot, date) },
                enabled = chosen != null,
                modifier = Modifier.align(Alignment.End),
            ) { Text(stringResource(R.string.clips_add_action)) }
        }
    }

    if (pickingDate) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(today)
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            dateEpochDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        }
                        pickingDate = false
                    },
                ) { Text(stringResource(R.string.action_done)) }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) { DatePicker(pickerState) }
    }
}
