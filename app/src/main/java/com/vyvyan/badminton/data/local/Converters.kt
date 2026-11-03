package com.vyvyan.badminton.data.local

import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalDate

class Converters {
    @TypeConverter fun localDateToEpochDay(date: LocalDate?): Long? = date?.toEpochDay()
    @TypeConverter fun epochDayToLocalDate(epochDay: Long?): LocalDate? = epochDay?.let(LocalDate::ofEpochDay)

    @TypeConverter fun instantToEpochMilli(instant: Instant?): Long? = instant?.toEpochMilli()
    @TypeConverter fun epochMilliToInstant(millis: Long?): Instant? = millis?.let(Instant::ofEpochMilli)
}
