package com.vyvyan.badminton.data.repository

import com.vyvyan.badminton.data.clips.ClipFiles
import com.vyvyan.badminton.data.local.AssignmentEntity
import com.vyvyan.badminton.data.local.ClipDao
import com.vyvyan.badminton.data.local.ClipEntity
import com.vyvyan.badminton.data.local.DrillDao
import com.vyvyan.badminton.data.local.PlanDao
import com.vyvyan.badminton.data.local.PlannedDrillEntity
import com.vyvyan.badminton.data.local.SketchCodec
import com.vyvyan.badminton.data.local.TacticDao
import com.vyvyan.badminton.data.local.TacticPlayEntity
import com.vyvyan.badminton.data.local.TraineeDao
import com.vyvyan.badminton.data.local.TrainingRecordDao
import com.vyvyan.badminton.data.local.TrainingRecordDrillEntity
import com.vyvyan.badminton.data.local.TrainingRecordEntity
import com.vyvyan.badminton.data.local.toEntity
import com.vyvyan.badminton.data.local.toModel
import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipDrawing
import com.vyvyan.badminton.domain.model.Sketch
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.model.DayPlan
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.RecordDrill
import com.vyvyan.badminton.domain.model.TacticPlay
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.domain.model.TrainingRecord
import com.vyvyan.badminton.domain.repository.ClipRepository
import com.vyvyan.badminton.domain.repository.DrillRepository
import com.vyvyan.badminton.domain.repository.PlanRepository
import com.vyvyan.badminton.domain.repository.TacticRepository
import com.vyvyan.badminton.domain.repository.TraineeRepository
import com.vyvyan.badminton.domain.repository.TrainingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

class RoomClipRepository @Inject constructor(
    private val dao: ClipDao,
    private val files: ClipFiles,
    private val clock: Clock,
) : ClipRepository {
    private fun ClipEntity.toModel() = Clip(id, shot, recordedOn, durationMs, sizeBytes, hitMs, files.path(fileName))

    override fun observeAll(): Flow<List<Clip>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    override fun observe(id: Long): Flow<Clip?> = dao.observe(id).map { it?.toModel() }

    override suspend fun add(sourceUri: String, shot: ClipShot, recordedOn: LocalDate): Boolean {
        val imported = files.import(sourceUri) ?: return false
        dao.insert(
            ClipEntity(
                fileName = imported.fileName,
                shot = shot,
                recordedOn = recordedOn,
                durationMs = imported.durationMs,
                sizeBytes = imported.sizeBytes,
                hitMs = null,
                addedAt = clock.instant(),
            ),
        )
        return true
    }

    override suspend fun setHit(id: Long, hitMs: Long) = dao.setHit(id, hitMs)
    override suspend fun setShot(id: Long, shot: ClipShot) = dao.setShot(id, shot)

    override fun observeDrawings(clipId: Long): Flow<List<ClipDrawing>> =
        dao.observeDrawings(clipId).map { list -> list.map { it.toModel() } }

    override suspend fun saveDrawing(clipId: Long, positionMs: Long, sketches: List<Sketch>) =
        dao.saveDrawing(clipId, positionMs, SketchCodec.encode(sketches))

    override suspend fun delete(id: Long) {
        val fileName = dao.fileName(id)
        dao.delete(id)
        fileName?.let { files.delete(it) }
    }
}

class RoomTraineeRepository @Inject constructor(private val dao: TraineeDao) : TraineeRepository {
    override fun observeAll(): Flow<List<Trainee>> = dao.observeAll().map { list -> list.map { it.toModel() } }
    override fun observe(id: Long): Flow<Trainee?> = dao.observe(id).map { it?.toModel() }

    override suspend fun upsert(trainee: Trainee): Long =
        if (trainee.id == 0L) dao.insert(trainee.toEntity()) else trainee.id.also { dao.update(trainee.toEntity()) }

    override suspend fun delete(id: Long) = dao.delete(id)
}

class RoomDrillRepository @Inject constructor(private val dao: DrillDao) : DrillRepository {
    override fun observeAll(): Flow<List<Drill>> = dao.observeActive().map { list -> list.map { it.toModel() } }
    override fun observe(id: Long): Flow<Drill?> = dao.observe(id).map { it?.toModel() }

    override suspend fun upsert(drill: Drill): Long =
        if (drill.id == 0L) dao.insert(drill.toEntity()) else drill.id.also { dao.update(drill.toEntity()) }

    override suspend fun delete(id: Long, today: LocalDate) = dao.archiveAndUnplanFuture(id, today)
}

class RoomPlanRepository @Inject constructor(private val dao: PlanDao) : PlanRepository {

    override fun observeRange(from: LocalDate, to: LocalDate): Flow<Map<LocalDate, DayPlan>> =
        combine(dao.observePlannedDrills(from, to), dao.observeAssignments(from, to)) { drills, assignments ->
            val drillsByDate = drills.map { it.toModel() }.groupBy { it.date }
            val assignmentsByDate = assignments.groupBy { it.date }
            (drillsByDate.keys + assignmentsByDate.keys).associateWith { date ->
                val dayAssignments = assignmentsByDate[date].orEmpty()
                DayPlan(
                    date = date,
                    drills = drillsByDate[date].orEmpty(),
                    assignedTraineeIds = dayAssignments.map { it.traineeId }.toSet(),
                    excusedTraineeIds = dayAssignments.filter { it.excused }.map { it.traineeId }.toSet(),
                )
            }
        }

    override fun observeDay(date: LocalDate): Flow<DayPlan> =
        observeRange(date, date).map { it[date] ?: DayPlan(date) }

    override suspend fun getDay(date: LocalDate): DayPlan = observeDay(date).first()

    override fun observeAssignedDates(traineeId: Long): Flow<List<LocalDate>> = dao.observeAssignedDates(traineeId)

    override fun observeAssignedDatesByTrainee(): Flow<Map<Long, List<LocalDate>>> =
        dao.observeAllAssignedDates().map { rows -> rows.groupBy({ it.traineeId }, { it.date }) }

    override fun observeExcusedDatesByTrainee(): Flow<Map<Long, List<LocalDate>>> =
        dao.observeAllExcusedDates().map { rows -> rows.groupBy({ it.traineeId }, { it.date }) }

    override suspend fun setExcused(traineeId: Long, date: LocalDate, excused: Boolean) =
        dao.setExcused(traineeId, date, excused)

    override suspend fun addDrill(date: LocalDate, drillId: Long, durationMin: Int?, reps: Int?, notes: String?): Long =
        dao.appendPlannedDrill(
            PlannedDrillEntity(date = date, drillId = drillId, position = 0, durationMin = durationMin, reps = reps, notes = notes),
        )

    override suspend fun updateDrill(plannedDrillId: Long, durationMin: Int?, reps: Int?, notes: String?) =
        dao.updatePlannedDrill(plannedDrillId, durationMin, reps, notes)

    override suspend fun removeDrill(plannedDrillId: Long) = dao.deletePlannedDrill(plannedDrillId)

    override suspend fun reorderDrills(date: LocalDate, orderedIds: List<Long>) = dao.reorder(date, orderedIds)

    override suspend fun assign(traineeId: Long, date: LocalDate) = dao.insertAssignment(AssignmentEntity(traineeId, date))

    override suspend fun unassign(traineeId: Long, date: LocalDate) = dao.unassign(traineeId, date)

    override suspend fun replaceDays(plans: List<DayPlan>) = dao.replaceDays(
        dates = plans.map { it.date },
        drills = plans.flatMap { plan ->
            plan.drills.map {
                PlannedDrillEntity(date = plan.date, drillId = it.drillId, position = it.position, durationMin = it.durationMin, reps = it.reps, notes = it.notes)
            }
        },
        assignments = plans.flatMap { plan -> plan.assignedTraineeIds.map { AssignmentEntity(it, plan.date) } },
    )
}

class RoomTrainingRepository @Inject constructor(private val dao: TrainingRecordDao) : TrainingRepository {
    override fun observeRecords(traineeId: Long): Flow<List<TrainingRecord>> =
        dao.observeForTrainee(traineeId).map { list -> list.map { it.toModel() } }

    override fun observeTrainedTraineeIds(date: LocalDate): Flow<Set<Long>> =
        dao.observeTraineeIdsOn(date).map { it.toSet() }

    override fun observeTrainedDatesByTrainee(): Flow<Map<Long, List<LocalDate>>> =
        dao.observeAllTrainedDates().map { rows -> rows.groupBy({ it.traineeId }, { it.date }) }

    override suspend fun isTrained(traineeId: Long, date: LocalDate): Boolean = dao.exists(traineeId, date)

    override suspend fun saveRecord(traineeId: Long, date: LocalDate, completedAt: Instant, drills: List<RecordDrill>) =
        dao.insertWithDrills(
            TrainingRecordEntity(traineeId = traineeId, date = date, completedAt = completedAt),
            drills.mapIndexed { index, drill ->
                TrainingRecordDrillEntity(
                    recordId = 0,
                    position = index,
                    drillName = drill.drillName,
                    category = drill.category,
                    durationMin = drill.durationMin,
                    reps = drill.reps,
                    otherSkills = drill.otherSkills,
                    drillId = drill.drillId,
                )
            },
        )

    override suspend fun countSessionsWithDrill(drillId: Long): Int = dao.countRecordsWithDrill(drillId)

    override suspend fun setPastDrillSkills(drillId: Long, category: DrillCategory, otherSkills: Set<DrillCategory>) =
        dao.setDrillSkills(drillId, category, otherSkills)

    override suspend fun deleteRecord(traineeId: Long, date: LocalDate) = dao.delete(traineeId, date)
}

class RoomTacticRepository @Inject constructor(
    private val dao: TacticDao,
    private val clock: Clock,
) : TacticRepository {
    override fun observeAll(): Flow<List<TacticPlay>> = dao.observeAll().map { plays -> plays.map { it.toModel() } }

    override suspend fun get(id: Long): TacticPlay? = dao.get(id)?.toModel()

    override suspend fun save(play: TacticPlay): Long =
        dao.save(TacticPlayEntity(play.id, play.name, play.mode, Instant.now(clock))) { playId ->
            play.frames.mapIndexed { position, frame -> frame.toEntity(playId, position) }
        }

    override suspend fun delete(id: Long) = dao.delete(id)
}
