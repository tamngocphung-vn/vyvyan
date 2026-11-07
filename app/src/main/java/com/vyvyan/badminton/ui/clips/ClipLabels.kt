package com.vyvyan.badminton.ui.clips

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.ui.components.currentLocale
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@get:StringRes
val ClipShot.labelRes: Int
    get() = when (this) {
        ClipShot.Smash -> R.string.clip_shot_smash
        ClipShot.StickSmash -> R.string.clip_shot_stick_smash
        ClipShot.Clear -> R.string.clip_shot_clear
    }

@Composable
@ReadOnlyComposable
fun clipDateText(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(currentLocale()))

/** "6.20 s", in the language's own number format. */
@Composable
@ReadOnlyComposable
fun secondsText(millis: Long): String =
    stringResource(R.string.clip_seconds, String.format(currentLocale(), "%.2f", millis / 1000.0))
