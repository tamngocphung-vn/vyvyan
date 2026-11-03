package com.vyvyan.badminton.testing

import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.repository.DrillRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

class FakeDrillRepository(initial: List<Drill> = emptyList()) : DrillRepository {
    val drills = MutableStateFlow(initial)
    val deleted = mutableListOf<Pair<Long, LocalDate>>()
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1

    override fun observeAll(): Flow<List<Drill>> = drills
    override fun observe(id: Long): Flow<Drill?> = drills.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun upsert(drill: Drill): Long {
        val saved = if (drill.id == 0L) drill.copy(id = nextId++) else drill
        drills.update { list -> list.filterNot { it.id == saved.id } + saved }
        return saved.id
    }

    override suspend fun delete(id: Long, today: LocalDate) {
        deleted += id to today
        drills.update { list -> list.filterNot { it.id == id } }
    }
}
