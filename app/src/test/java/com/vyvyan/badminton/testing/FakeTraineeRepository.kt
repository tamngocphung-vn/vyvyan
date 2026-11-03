package com.vyvyan.badminton.testing

import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.domain.repository.TraineeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeTraineeRepository(initial: List<Trainee> = emptyList()) : TraineeRepository {
    val trainees = MutableStateFlow(initial)
    val deletedIds = mutableListOf<Long>()
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1

    override fun observeAll(): Flow<List<Trainee>> = trainees.map { list -> list.sortedBy { it.name.lowercase() } }
    override fun observe(id: Long): Flow<Trainee?> = trainees.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun upsert(trainee: Trainee): Long {
        val saved = if (trainee.id == 0L) trainee.copy(id = nextId++) else trainee
        trainees.update { list -> list.filterNot { it.id == saved.id } + saved }
        return saved.id
    }

    override suspend fun delete(id: Long) {
        deletedIds += id
        trainees.update { list -> list.filterNot { it.id == id } }
    }
}
