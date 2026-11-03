package com.vyvyan.badminton.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreakCalculatorTest {

    private val today = LocalDate.of(2026, 11, 10)
    private fun day(d: Int) = LocalDate.of(2026, 11, d)

    private fun streaks(assigned: List<Int>, trained: List<Int>) =
        StreakCalculator.calculate(assigned.map(::day), trained.map(::day), today)

    @Test
    fun `no sessions means zero streaks`() {
        assertEquals(Streaks(0, 0), streaks(assigned = emptyList(), trained = emptyList()))
    }

    @Test
    fun `consecutive trained sessions count even with gap days between them`() {
        assertEquals(Streaks(3, 3), streaks(assigned = listOf(2, 5, 9), trained = listOf(2, 5, 9)))
    }

    @Test
    fun `missed past session breaks the streak`() {
        // 2 trained, 5 missed, 7 and 9 trained
        assertEquals(Streaks(2, 2), streaks(assigned = listOf(2, 5, 7, 9), trained = listOf(2, 7, 9)))
    }

    @Test
    fun `best streak is kept after a miss`() {
        assertEquals(Streaks(1, 3), streaks(assigned = listOf(1, 2, 3, 5, 8), trained = listOf(1, 2, 3, 8)))
    }

    @Test
    fun `today not ticked yet neither counts nor breaks`() {
        assertEquals(Streaks(2, 2), streaks(assigned = listOf(6, 8, 10), trained = listOf(6, 8)))
    }

    @Test
    fun `today ticked counts`() {
        assertEquals(Streaks(3, 3), streaks(assigned = listOf(6, 8, 10), trained = listOf(6, 8, 10)))
    }

    @Test
    fun `future assignments are ignored`() {
        assertEquals(Streaks(1, 1), streaks(assigned = listOf(9, 12, 15), trained = listOf(9)))
    }

    @Test
    fun `last session missed means current streak is zero`() {
        assertEquals(Streaks(0, 2), streaks(assigned = listOf(3, 4, 9), trained = listOf(3, 4)))
    }

    @Test
    fun `excused days neither count nor break the streak`() {
        val result = StreakCalculator.calculate(
            assigned = listOf(2, 4, 6, 8).map(::day),
            trained = listOf(2, 6, 8).map(::day),
            today = today,
            excused = listOf(day(4)),
        )
        assertEquals(Streaks(3, 3), result)
    }
}
