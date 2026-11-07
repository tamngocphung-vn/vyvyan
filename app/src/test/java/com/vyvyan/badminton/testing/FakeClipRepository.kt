package com.vyvyan.badminton.testing

import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.repository.ClipRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

class FakeClipRepository(initial: List<Clip> = emptyList()) : ClipRepository {
    val clips = MutableStateFlow(initial)
    var addSucceeds = true
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1

    override fun observeAll(): Flow<List<Clip>> =
        clips.map { list -> list.sortedWith(compareByDescending<Clip> { it.recordedOn }.thenByDescending { it.id }) }

    override fun observeForTrainee(traineeId: Long): Flow<List<Clip>> =
        clips.map { list -> list.filter { it.traineeId == traineeId }.sortedWith(compareByDescending<Clip> { it.recordedOn }.thenByDescending { it.id }) }

    override fun observe(id: Long): Flow<Clip?> = clips.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun add(traineeId: Long, sourceUri: String, shot: ClipShot, recordedOn: LocalDate): Boolean {
        if (addSucceeds) clips.update { it + Clip(nextId++, traineeId, shot, recordedOn, 10_000, 1_000, null, sourceUri) }
        return addSucceeds
    }

    override suspend fun setHit(id: Long, hitMs: Long) = change(id) { it.copy(hitMs = hitMs) }
    override suspend fun setShot(id: Long, shot: ClipShot) = change(id) { it.copy(shot = shot) }
    override suspend fun delete(id: Long) = clips.update { list -> list.filterNot { it.id == id } }

    private fun change(id: Long, edit: (Clip) -> Clip) = clips.update { list -> list.map { if (it.id == id) edit(it) else it } }
}
