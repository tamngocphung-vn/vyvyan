package com.vyvyan.badminton.ui.components

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The UI locale, read so that composables update when the user changes language. */
@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** The weekday, day and month in the language's own order, like "Friday, November 6". */
@Composable
@ReadOnlyComposable
fun weekdayDateText(date: LocalDate, showYear: Boolean): String {
    val locale = currentLocale()
    val skeleton = if (showYear) "EEEEdMMMMy" else "EEEEdMMMM"
    return date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
}
