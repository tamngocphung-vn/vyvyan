package com.vyvyan.badminton.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DayStatusTest {

    private val today = LocalDate.of(2026, 11, 10)

    @Test
    fun `each assigned day gets the right status`() {
        val trained = today.minusDays(4)
        val excused = today.minusDays(3)
        val missed = today.minusDays(2)
        val tomorrow = today.plusDays(1)

        val statuses = dayStatuses(
            assigned = listOf(trained, excused, missed, today, tomorrow),
            trained = listOf(trained),
            excused = listOf(excused),
            today = today,
        )

        assertEquals(
            mapOf(
                trained to DayStatus.Trained,
                excused to DayStatus.Excused,
                missed to DayStatus.Missed,
                today to DayStatus.Scheduled, // not over yet, so not missed
                tomorrow to DayStatus.Scheduled,
            ),
            statuses,
        )
    }

    @Test
    fun `today counts as trained once ticked`() {
        val statuses = dayStatuses(listOf(today), listOf(today), emptyList(), today)

        assertEquals(DayStatus.Trained, statuses[today])
    }

    @Test
    fun `days without an assignment have no status`() {
        assertEquals(emptyMap<LocalDate, DayStatus>(), dayStatuses(emptyList(), emptyList(), emptyList(), today))
    }
}
