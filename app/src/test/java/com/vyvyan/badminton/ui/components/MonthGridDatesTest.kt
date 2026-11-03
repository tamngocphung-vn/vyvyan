package com.vyvyan.badminton.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class MonthGridDatesTest {

    @Test
    fun `november 2026 starting sunday has five weeks`() {
        val weeks = monthGridDates(YearMonth.of(2026, 11), DayOfWeek.SUNDAY)

        assertEquals(5, weeks.size)
        assertEquals(LocalDate.of(2026, 11, 1), weeks.first().first()) // Nov 1, 2026 is a Sunday
        assertEquals(LocalDate.of(2026, 12, 5), weeks.last().last())
    }

    @Test
    fun `november 2026 starting monday has six weeks`() {
        val weeks = monthGridDates(YearMonth.of(2026, 11), DayOfWeek.MONDAY)

        assertEquals(6, weeks.size)
        assertEquals(LocalDate.of(2026, 10, 26), weeks.first().first())
        assertEquals(LocalDate.of(2026, 12, 6), weeks.last().last())
    }

    @Test
    fun `february 2026 starting sunday fits exactly four weeks`() {
        val weeks = monthGridDates(YearMonth.of(2026, 2), DayOfWeek.SUNDAY)

        assertEquals(4, weeks.size)
        assertEquals(LocalDate.of(2026, 2, 1), weeks.first().first())
        assertEquals(LocalDate.of(2026, 2, 28), weeks.last().last())
    }

    @Test
    fun `every week has seven consecutive days starting on the chosen weekday`() {
        val weeks = monthGridDates(YearMonth.of(2026, 3), DayOfWeek.MONDAY)

        weeks.forEach { week ->
            assertEquals(7, week.size)
            assertEquals(DayOfWeek.MONDAY, week.first().dayOfWeek)
            week.zipWithNext().forEach { (a, b) -> assertEquals(a.plusDays(1), b) }
        }
        assertTrue(weeks.flatten().containsAll((1..31).map { LocalDate.of(2026, 3, it) }))
    }
}
