package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.Attendance
import com.vyvyan.badminton.domain.model.DayPlan
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.PlannedDrill
import com.vyvyan.badminton.testing.FakePlanRepository
import com.vyvyan.badminton.testing.FakeTrainingRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

class SetAttendanceUseCaseTest {

    private val today = LocalDate.of(2026, 11, 10)
    private val clock = Clock.fixed(today.atTime(18, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val trainee = 7L

    private val plans = FakePlanRepository()
    private val training = FakeTrainingRepository()
    private val setAttendance = SetAttendanceUseCase(plans, training, clock)

    private fun planned(date: LocalDate, position: Int, name: String) =
        PlannedDrill(id = position.toLong(), date = date, drillId = 1, drillName = name, category = DrillCategory.Footwork, position = position)

    private fun excused(date: LocalDate) = trainee in plans.days[date]!!.excusedTraineeIds

    @Test
    fun `future date is rejected for trained and excused`() = runTest {
        val tomorrow = today.plusDays(1)
        plans.days[tomorrow] = DayPlan(tomorrow, assignedTraineeIds = setOf(trainee))

        assertEquals(AttendanceResult.FutureDate, setAttendance(trainee, tomorrow, Attendance.Trained))
        assertEquals(AttendanceResult.FutureDate, setAttendance(trainee, tomorrow, Attendance.Excused))
        assertTrue(training.records.isEmpty())
        assertFalse(excused(tomorrow))
    }

    @Test
    fun `trained saves all of a drill's skills in the snapshot`() = runTest {
        val drill = planned(today, 0, "Jump smash").copy(category = DrillCategory.Smash, otherSkills = setOf(DrillCategory.Footwork))
        plans.days[today] = DayPlan(today, listOf(drill), setOf(trainee))

        setAttendance(trainee, today, Attendance.Trained)

        val saved = training.records.single().drills.single()
        assertEquals(setOf(DrillCategory.Smash, DrillCategory.Footwork), saved.skills)
        assertEquals(drill.drillId, saved.drillId) // so its skills can be corrected later
    }

    @Test
    fun `unassigned trainee is rejected`() = runTest {
        plans.days[today] = DayPlan(today, assignedTraineeIds = setOf(99))

        assertEquals(AttendanceResult.NotAssigned, setAttendance(trainee, today, Attendance.Trained))
        assertEquals(AttendanceResult.NotAssigned, setAttendance(trainee, today, Attendance.Excused))
        assertTrue(training.records.isEmpty())
    }

    @Test
    fun `trained today snapshots drills in day order`() = runTest {
        plans.days[today] = DayPlan(
            today,
            drills = listOf(planned(today, 1, "Smash ladder"), planned(today, 0, "Shadow footwork")),
            assignedTraineeIds = setOf(trainee),
        )

        assertEquals(AttendanceResult.Success, setAttendance(trainee, today, Attendance.Trained))

        val record = training.records.single()
        assertEquals(today, record.date)
        assertEquals(clock.instant(), record.completedAt)
        assertEquals(listOf("Shadow footwork", "Smash ladder"), record.drills.map { it.drillName })
    }

    @Test
    fun `past day is allowed`() = runTest {
        val lastWeek = today.minusDays(7)
        plans.days[lastWeek] = DayPlan(lastWeek, assignedTraineeIds = setOf(trainee))

        assertEquals(AttendanceResult.Success, setAttendance(trainee, lastWeek, Attendance.Trained))
        assertEquals(lastWeek, training.records.single().date)
    }

    @Test
    fun `trained twice keeps the first snapshot`() = runTest {
        plans.days[today] = DayPlan(today, listOf(planned(today, 0, "Net kills")), setOf(trainee))
        setAttendance(trainee, today, Attendance.Trained)

        plans.days[today] = DayPlan(today, listOf(planned(today, 0, "Something else")), setOf(trainee))
        assertEquals(AttendanceResult.Success, setAttendance(trainee, today, Attendance.Trained))

        assertEquals(listOf("Net kills"), training.records.single().drills.map { it.drillName })
    }

    @Test
    fun `excused replaces trained and trained replaces excused`() = runTest {
        plans.days[today] = DayPlan(today, assignedTraineeIds = setOf(trainee))

        setAttendance(trainee, today, Attendance.Trained)
        setAttendance(trainee, today, Attendance.Excused)
        assertTrue(training.records.isEmpty())
        assertTrue(excused(today))

        setAttendance(trainee, today, Attendance.Trained)
        assertEquals(1, training.records.size)
        assertFalse(excused(today))
    }

    @Test
    fun `unmarked clears both, even on a future day`() = runTest {
        plans.days[today] = DayPlan(today, assignedTraineeIds = setOf(trainee))
        setAttendance(trainee, today, Attendance.Excused)

        assertEquals(AttendanceResult.Success, setAttendance(trainee, today, Attendance.Unmarked))
        assertFalse(excused(today))
        assertTrue(training.records.isEmpty())

        val tomorrow = today.plusDays(1)
        plans.days[tomorrow] = DayPlan(tomorrow, assignedTraineeIds = setOf(trainee))
        assertEquals(AttendanceResult.Success, setAttendance(trainee, tomorrow, Attendance.Unmarked))
    }
}
