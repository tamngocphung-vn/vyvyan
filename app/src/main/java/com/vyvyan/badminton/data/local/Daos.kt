package com.vyvyan.badminton.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.model.DrillCategory
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface TraineeDao {
    @Query("SELECT * FROM trainee ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<TraineeEntity>>

    @Query("SELECT * FROM trainee WHERE id = :id")
    fun observe(id: Long): Flow<TraineeEntity?>

    @Insert
    suspend fun insert(trainee: TraineeEntity): Long

    @Update
    suspend fun update(trainee: TraineeEntity)

    /** Assignments and training records go with it (foreign-key CASCADE). */
    @Query("DELETE FROM trainee WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ClipDao {
    @Query("SELECT * FROM clip ORDER BY recordedOn DESC, id DESC")
    fun observeAll(): Flow<List<ClipEntity>>

    @Query("SELECT * FROM clip WHERE id = :id")
    fun observe(id: Long): Flow<ClipEntity?>

    @Query("SELECT fileName FROM clip WHERE id = :id")
    suspend fun fileName(id: Long): String?

    @Insert
    suspend fun insert(clip: ClipEntity): Long

    @Query("UPDATE clip SET hitMs = :hitMs WHERE id = :id")
    suspend fun setHit(id: Long, hitMs: Long)

    @Query("UPDATE clip SET shot = :shot WHERE id = :id")
    suspend fun setShot(id: Long, shot: ClipShot)

    @Query("DELETE FROM clip WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM clip_drawing WHERE clipId = :clipId ORDER BY positionMs")
    fun observeDrawings(clipId: Long): Flow<List<ClipDrawingEntity>>

    @Query("DELETE FROM clip_drawing WHERE clipId = :clipId AND positionMs = :positionMs")
    suspend fun deleteDrawing(clipId: Long, positionMs: Long)

    @Insert
    suspend fun insertDrawing(drawing: ClipDrawingEntity)

    /** One row per moment: replaces what was drawn there, or removes it when nothing is left. */
    @Transaction
    suspend fun saveDrawing(clipId: Long, positionMs: Long, sketches: String) {
        deleteDrawing(clipId, positionMs)
        if (sketches.isNotEmpty()) insertDrawing(ClipDrawingEntity(clipId = clipId, positionMs = positionMs, sketches = sketches))
    }
}

@Dao
interface DrillDao {
    @Query("SELECT * FROM drill WHERE archived = 0 ORDER BY category, name COLLATE NOCASE")
    fun observeActive(): Flow<List<DrillEntity>>

    @Query("SELECT * FROM drill WHERE id = :id AND archived = 0")
    fun observe(id: Long): Flow<DrillEntity?>

    @Insert
    suspend fun insert(drill: DrillEntity): Long

    @Update
    suspend fun update(drill: DrillEntity)

    @Query("UPDATE drill SET archived = 1 WHERE id = :id")
    suspend fun archive(id: Long)

    @Query("DELETE FROM planned_drill WHERE drillId = :drillId AND date > :today")
    suspend fun deletePlannedAfter(drillId: Long, today: LocalDate)

    @Transaction
    suspend fun archiveAndUnplanFuture(id: Long, today: LocalDate) {
        archive(id)
        deletePlannedAfter(id, today)
    }
}

@Dao
interface PlanDao {
    @Query(
        """
        SELECT pd.id, pd.date, pd.drillId, d.name AS drillName, d.category, pd.position,
               pd.durationMin, pd.reps, pd.notes, d.otherSkills
        FROM planned_drill pd JOIN drill d ON d.id = pd.drillId
        WHERE pd.date BETWEEN :from AND :to
        ORDER BY pd.date, pd.position
        """,
    )
    fun observePlannedDrills(from: LocalDate, to: LocalDate): Flow<List<PlannedDrillRow>>

    @Query("SELECT * FROM assignment WHERE date BETWEEN :from AND :to")
    fun observeAssignments(from: LocalDate, to: LocalDate): Flow<List<AssignmentEntity>>

    @Query("SELECT date FROM assignment WHERE traineeId = :traineeId ORDER BY date")
    fun observeAssignedDates(traineeId: Long): Flow<List<LocalDate>>

    @Query("SELECT traineeId, date FROM assignment")
    fun observeAllAssignedDates(): Flow<List<TraineeDateRow>>

    @Query("SELECT traineeId, date FROM assignment WHERE excused = 1")
    fun observeAllExcusedDates(): Flow<List<TraineeDateRow>>

    @Query("UPDATE assignment SET excused = :excused WHERE traineeId = :traineeId AND date = :date")
    suspend fun setExcused(traineeId: Long, date: LocalDate, excused: Boolean)

    @Query("SELECT COALESCE(MAX(position), -1) FROM planned_drill WHERE date = :date")
    suspend fun maxPosition(date: LocalDate): Int

    @Insert
    suspend fun insertPlannedDrill(plannedDrill: PlannedDrillEntity): Long

    @Transaction
    suspend fun appendPlannedDrill(plannedDrill: PlannedDrillEntity): Long =
        insertPlannedDrill(plannedDrill.copy(position = maxPosition(plannedDrill.date) + 1))

    @Query("UPDATE planned_drill SET durationMin = :durationMin, reps = :reps, notes = :notes WHERE id = :id")
    suspend fun updatePlannedDrill(id: Long, durationMin: Int?, reps: Int?, notes: String?)

    @Query("DELETE FROM planned_drill WHERE id = :id")
    suspend fun deletePlannedDrill(id: Long)

    @Query("UPDATE planned_drill SET position = :position WHERE id = :id AND date = :date")
    suspend fun setPosition(id: Long, date: LocalDate, position: Int)

    @Transaction
    suspend fun reorder(date: LocalDate, orderedIds: List<Long>) {
        orderedIds.forEachIndexed { index, id -> setPosition(id, date, index) }
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAssignment(assignment: AssignmentEntity)

    @Query("DELETE FROM assignment WHERE traineeId = :traineeId AND date = :date")
    suspend fun deleteAssignment(traineeId: Long, date: LocalDate)

    @Query("DELETE FROM training_record WHERE traineeId = :traineeId AND date = :date")
    suspend fun deleteRecord(traineeId: Long, date: LocalDate)

    @Transaction
    suspend fun unassign(traineeId: Long, date: LocalDate) {
        deleteRecord(traineeId, date)
        deleteAssignment(traineeId, date)
    }

    @Query("DELETE FROM planned_drill WHERE date IN (:dates)")
    suspend fun deletePlannedDrills(dates: List<LocalDate>)

    @Query("DELETE FROM assignment WHERE date IN (:dates)")
    suspend fun deleteAssignments(dates: List<LocalDate>)

    @Insert
    suspend fun insertPlannedDrills(drills: List<PlannedDrillEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAssignments(assignments: List<AssignmentEntity>)

    @Transaction
    suspend fun replaceDays(dates: List<LocalDate>, drills: List<PlannedDrillEntity>, assignments: List<AssignmentEntity>) {
        deletePlannedDrills(dates)
        deleteAssignments(dates)
        insertPlannedDrills(drills)
        insertAssignments(assignments)
    }
}

@Dao
interface TrainingRecordDao {
    @Transaction
    @Query("SELECT * FROM training_record WHERE traineeId = :traineeId ORDER BY date DESC")
    fun observeForTrainee(traineeId: Long): Flow<List<RecordWithDrills>>

    @Query("SELECT traineeId FROM training_record WHERE date = :date")
    fun observeTraineeIdsOn(date: LocalDate): Flow<List<Long>>

    @Query("SELECT traineeId, date FROM training_record")
    fun observeAllTrainedDates(): Flow<List<TraineeDateRow>>

    @Query("SELECT EXISTS(SELECT 1 FROM training_record WHERE traineeId = :traineeId AND date = :date)")
    suspend fun exists(traineeId: Long, date: LocalDate): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRecord(record: TrainingRecordEntity): Long

    @Insert
    suspend fun insertDrills(drills: List<TrainingRecordDrillEntity>)

    /** Inserts the record and its drill snapshot together. Does nothing if one already exists. */
    @Transaction
    suspend fun insertWithDrills(record: TrainingRecordEntity, drills: List<TrainingRecordDrillEntity>) {
        val recordId = insertRecord(record)
        if (recordId == -1L) return
        insertDrills(drills.map { it.copy(recordId = recordId) })
    }

    @Query("DELETE FROM training_record WHERE traineeId = :traineeId AND date = :date")
    suspend fun delete(traineeId: Long, date: LocalDate)

    @Query("SELECT COUNT(DISTINCT recordId) FROM training_record_drill WHERE drillId = :drillId")
    suspend fun countRecordsWithDrill(drillId: Long): Int

    @Query("UPDATE training_record_drill SET category = :category, otherSkills = :otherSkills WHERE drillId = :drillId")
    suspend fun setDrillSkills(drillId: Long, category: DrillCategory, otherSkills: Set<DrillCategory>)
}

@Dao
interface TacticDao {
    @Transaction
    @Query("SELECT * FROM tactic_play ORDER BY updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<PlayWithFrames>>

    @Transaction
    @Query("SELECT * FROM tactic_play WHERE id = :id")
    suspend fun get(id: Long): PlayWithFrames?

    @Insert
    suspend fun insertPlay(play: TacticPlayEntity): Long

    @Update
    suspend fun updatePlay(play: TacticPlayEntity)

    @Query("DELETE FROM tactic_frame WHERE playId = :playId")
    suspend fun deleteFrames(playId: Long)

    @Insert
    suspend fun insertFrames(frames: List<TacticFrameEntity>)

    @Query("DELETE FROM tactic_play WHERE id = :id")
    suspend fun delete(id: Long)

    /** Writes the play and replaces all its frames in one transaction. Returns the play's id. */
    @Transaction
    suspend fun save(play: TacticPlayEntity, frames: (playId: Long) -> List<TacticFrameEntity>): Long {
        val id = if (play.id == 0L) insertPlay(play) else play.id.also { updatePlay(play) }
        deleteFrames(id)
        insertFrames(frames(id))
        return id
    }
}
