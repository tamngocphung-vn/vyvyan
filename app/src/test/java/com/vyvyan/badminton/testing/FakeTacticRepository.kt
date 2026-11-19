package com.vyvyan.badminton.testing

import com.vyvyan.badminton.domain.model.TacticPlay
import com.vyvyan.badminton.domain.repository.TacticRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant

class FakeTacticRepository(initial: List<TacticPlay> = emptyList()) : TacticRepository {
    val plays = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1
    private var saves = 0L

    override fun observeAll(): Flow<List<TacticPlay>> = plays.map { list -> list.sortedByDescending { it.updatedAt } }

    override suspend fun get(id: Long): TacticPlay? = plays.value.firstOrNull { it.id == id }

    override suspend fun save(play: TacticPlay): Long {
        val id = if (play.id == 0L) nextId++ else play.id
        val stored = play.copy(id = id, updatedAt = Instant.ofEpochSecond(++saves))
        plays.update { list -> list.filterNot { it.id == id } + stored }
        return id
    }

    override suspend fun delete(id: Long) = plays.update { list -> list.filterNot { it.id == id } }
}
