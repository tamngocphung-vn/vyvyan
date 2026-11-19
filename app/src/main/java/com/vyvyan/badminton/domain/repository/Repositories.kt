package com.vyvyan.badminton.domain.repository

import com.vyvyan.badminton.domain.model.AppLanguage
import com.vyvyan.badminton.domain.model.AppSettings
import com.vyvyan.badminton.domain.model.AppTheme
import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipDrawing
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.model.DayPlan
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.Sketch
import com.vyvyan.badminton.domain.model.RecordDrill
import com.vyvyan.badminton.domain.model.TacticPlay
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.domain.model.TrainingRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant
import java.time.LocalDate

/** This device's preferences. Not part of the training data. */
interface SettingsRepository {
    val settings: StateFlow<AppSettings>
    fun setTheme(theme: AppTheme)
    fun setLanguage(language: AppLanguage)
}

interface ClipRepository {
    /** The whole clip library, newest first. */
    fun observeAll(): Flow<List<Clip>>
    fun observe(id: Long): Flow<Clip?>

    /** Copies the video at [sourceUri] in. Returns false if it can't be read as a video. */
    suspend fun add(sourceUri: String, shot: ClipShot, recordedOn: LocalDate): Boolean
    suspend fun setHit(id: Long, hitMs: Long)
    suspend fun setShot(id: Long, shot: ClipShot)

    /** What the coach drew on the clip, one entry per moment, earliest first. */
    fun observeDrawings(clipId: Long): Flow<List<ClipDrawing>>

    /** Replaces what's drawn at [positionMs]; an empty list removes the moment. */
    suspend fun saveDrawing(clipId: Long, positionMs: Long, sketches: List<Sketch>)

    /** Also deletes the video file. */
    suspend fun delete(id: Long)
}

/** Saved plays on the Tactics tab. */
interface TacticRepository {
    /** Most recently saved first. */
    fun observeAll(): Flow<List<TacticPlay>>
    suspend fun get(id: Long): TacticPlay?

    /** Inserts when [TacticPlay.id] is 0, otherwise replaces the play and all its frames. Returns the id. */
    suspend fun save(play: TacticPlay): Long
    suspend fun delete(id: Long)
}

interface TraineeRepository {
    fun observeAll(): Flow<List<Trainee>>
    fun observe(id: Long): Flow<Trainee?>

    /** Inserts when [Trainee.id] is 0, otherwise updates. Returns the id. */
    suspend fun upsert(trainee: Trainee): Long

    /** Also deletes the trainee's assignments and training records. */
    suspend fun delete(id: Long)
}

interface DrillRepository {
    /** Library drills (deleted ones excluded), by category then name. */
    fun observeAll(): Flow<List<Drill>>
    fun observe(id: Long): Flow<Drill?>

    /** Inserts when [Drill.id] is 0, otherwise updates. Returns the id. */
    suspend fun upsert(drill: Drill): Long

    /**
     * Removes the drill from the library and from days after [today]. Past and today's plans keep
     * it, and training records are never touched.
     */
    suspend fun delete(id: Long, today: LocalDate)
}

interface PlanRepository {
    /** Day plans between [from] and [to] inclusive. Days with nothing planned are left out. */
    fun observeRange(from: LocalDate, to: LocalDate): Flow<Map<LocalDate, DayPlan>>
    fun observeDay(date: LocalDate): Flow<DayPlan>
    suspend fun getDay(date: LocalDate): DayPlan

    /** All dates the trainee is assigned to, oldest first. */
    fun observeAssignedDates(traineeId: Long): Flow<List<LocalDate>>

    /** Every trainee's assigned dates (excused ones included), keyed by trainee id. */
    fun observeAssignedDatesByTrainee(): Flow<Map<Long, List<LocalDate>>>

    /** Every trainee's excused dates, keyed by trainee id. */
    fun observeExcusedDatesByTrainee(): Flow<Map<Long, List<LocalDate>>>

    /** Low-level write. Use [com.vyvyan.badminton.domain.SetAttendanceUseCase], which enforces the rules. */
    suspend fun setExcused(traineeId: Long, date: LocalDate, excused: Boolean)

    /** Appends the drill to the end of the day. Returns the planned drill's id. */
    suspend fun addDrill(date: LocalDate, drillId: Long, durationMin: Int?, reps: Int?, notes: String?): Long
    suspend fun updateDrill(plannedDrillId: Long, durationMin: Int?, reps: Int?, notes: String?)
    suspend fun removeDrill(plannedDrillId: Long)

    /** Sets the day's order to [orderedIds]. */
    suspend fun reorderDrills(date: LocalDate, orderedIds: List<Long>)

    suspend fun assign(traineeId: Long, date: LocalDate)

    /** Also removes the trainee's training record for that day, if any. */
    suspend fun unassign(traineeId: Long, date: LocalDate)

    /**
     * Makes each given day's drills and assignments exactly [plans]' in one transaction, so a failure
     * can't leave a week half copied. Drill ids and names are ignored, and nobody is marked as excused.
     * Low-level write that keeps training records. Use [com.vyvyan.badminton.domain.CopyWeekUseCase].
     */
    suspend fun replaceDays(plans: List<DayPlan>)
}

interface TrainingRepository {
    /** The trainee's completed sessions, newest first. */
    fun observeRecords(traineeId: Long): Flow<List<TrainingRecord>>

    /** Ids of trainees ticked as trained on [date]. */
    fun observeTrainedTraineeIds(date: LocalDate): Flow<Set<Long>>

    /** Every trainee's trained dates, keyed by trainee id. */
    fun observeTrainedDatesByTrainee(): Flow<Map<Long, List<LocalDate>>>

    suspend fun isTrained(traineeId: Long, date: LocalDate): Boolean

    /** Low-level write. Use [com.vyvyan.badminton.domain.SetAttendanceUseCase], which enforces the rules. */
    suspend fun saveRecord(traineeId: Long, date: LocalDate, completedAt: Instant, drills: List<RecordDrill>)
    suspend fun deleteRecord(traineeId: Long, date: LocalDate)

    /** How many recorded sessions include the library drill [drillId]. */
    suspend fun countSessionsWithDrill(drillId: Long): Int

    /**
     * Corrects the skills saved with past sessions of [drillId], only when the coach asks. Everything else in the
     * snapshot stays as it was.
     */
    suspend fun setPastDrillSkills(drillId: Long, category: DrillCategory, otherSkills: Set<DrillCategory>)
}
