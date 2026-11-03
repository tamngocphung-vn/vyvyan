package com.vyvyan.badminton.ui.trainees

import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.testing.FakePlanRepository
import com.vyvyan.badminton.testing.FakeTraineeRepository
import com.vyvyan.badminton.testing.FakeTrainingRepository
import com.vyvyan.badminton.testing.MainDispatcherRule
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class TraineesViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 11, 10)
    private val clock = Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

    @Test
    fun `each trainee shows their current streak`() = runTest {
        val trainees = FakeTraineeRepository(
            listOf(
                Trainee(1, "Vivian", avatarKey = "eevee", createdAt = Instant.EPOCH),
                Trainee(2, "An", avatarKey = "raichu", createdAt = Instant.EPOCH),
            ),
        )
        val plans = FakePlanRepository()
        val training = FakeTrainingRepository()
        // Vivian: trained on both past sessions. An: missed the last one.
        listOf(today.minusDays(5), today.minusDays(2)).forEach { day ->
            plans.assign(1, day)
            plans.assign(2, day)
            training.saveRecord(1, day, Instant.EPOCH, emptyList())
        }
        training.saveRecord(2, today.minusDays(5), Instant.EPOCH, emptyList())

        val ready = TraineesViewModel(trainees, plans, training, clock).uiState
            .filterIsInstance<TraineesUiState.Ready>().first()

        assertEquals(listOf("An" to 0, "Vivian" to 2), ready.items.map { it.trainee.name to it.currentStreak })
    }
}
