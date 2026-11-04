package com.vyvyan.badminton.data.local

import androidx.room.TypeConverter
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.DrillFormat
import java.time.Instant
import java.time.LocalDate

class Converters {
    @TypeConverter fun localDateToEpochDay(date: LocalDate?): Long? = date?.toEpochDay()
    @TypeConverter fun epochDayToLocalDate(epochDay: Long?): LocalDate? = epochDay?.let(LocalDate::ofEpochDay)

    @TypeConverter fun instantToEpochMilli(instant: Instant?): Long? = instant?.toEpochMilli()
    @TypeConverter fun epochMilliToInstant(millis: Long?): Instant? = millis?.let(Instant::ofEpochMilli)

    // Tags are enum names separated by commas. Order is kept.
    @TypeConverter fun skillsToText(skills: Set<DrillCategory>): String = skills.joinToString(",") { it.name }
    @TypeConverter fun textToSkills(text: String): Set<DrillCategory> = text.names().map(DrillCategory::valueOf).toSet()

    @TypeConverter fun formatsToText(formats: Set<DrillFormat>): String = formats.joinToString(",") { it.name }
    @TypeConverter fun textToFormats(text: String): Set<DrillFormat> = text.names().map(DrillFormat::valueOf).toSet()

    private fun String.names() = split(",").filter { it.isNotEmpty() }
}
