package com.vyvyan.badminton.testing

import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.RecordDrill
import com.vyvyan.badminton.domain.model.TrainingRecord
import com.vyvyan.badminton.domain.repository.TrainingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.LocalDate

class FakeTrainingRepository : TrainingRepository {
    val recordsFlow = MutableStateFlow<List<TrainingRecord>>(emptyList())
    val records: List<TrainingRecord> get() = recordsFlow.value

    override suspend fun isTrained(traineeId: Long, date: LocalDate) =
        records.any { it.traineeId == traineeId && it.date == date }

    override suspend fun saveRecord(traineeId: Long, date: LocalDate, completedAt: Instant, drills: List<RecordDrill>) {
        recordsFlow.update { it + TrainingRecord(traineeId = traineeId, date = date, completedAt = completedAt, drills = drills) }
    }

    override suspend fun deleteRecord(traineeId: Long, date: LocalDate) {
        recordsFlow.update { list -> list.filterNot { it.traineeId == traineeId && it.date == date } }
    }

    override fun observeRecords(traineeId: Long): Flow<List<TrainingRecord>> =
        recordsFlow.map { list -> list.filter { it.traineeId == traineeId }.sortedByDescending { it.date } }

    override fun observeTrainedTraineeIds(date: LocalDate): Flow<Set<Long>> =
        recordsFlow.map { list -> list.filter { it.date == date }.map { it.traineeId }.toSet() }

    override fun observeTrainedDatesByTrainee(): Flow<Map<Long, List<LocalDate>>> =
        recordsFlow.map { list -> list.groupBy({ it.traineeId }, { it.date }) }

    override suspend fun countSessionsWithDrill(drillId: Long): Int = records.count { record -> record.drills.any { it.drillId == drillId } }

    override suspend fun setPastDrillSkills(drillId: Long, category: DrillCategory, otherSkills: Set<DrillCategory>) =
        recordsFlow.update { list ->
            list.map { record ->
                record.copy(drills = record.drills.map { if (it.drillId == drillId) it.copy(category = category, otherSkills = otherSkills) else it })
            }
        }
}
