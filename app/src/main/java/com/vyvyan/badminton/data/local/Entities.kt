package com.vyvyan.badminton.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.DrillFormat
import com.vyvyan.badminton.domain.model.Hand
import com.vyvyan.badminton.domain.model.Level
import com.vyvyan.badminton.domain.model.TacticMode
import java.time.Instant
import java.time.LocalDate

@Entity(tableName = "trainee")
data class TraineeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val nickname: String?,
    val birthYear: Int?,
    val level: Level,
    val dominantHand: Hand,
    val avatarKey: String,
    val createdAt: Instant,
    /** Added in DB version 3. */
    val coachNote: String? = null,
)

/** Deleting a drill only sets [archived], so past days keep showing it. */
@Entity(tableName = "drill")
data class DrillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: DrillCategory,
    val defaultDurationMin: Int?,
    val defaultReps: Int?,
    val description: String?,
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false,
    /** Tags, added in DB version 4. [category] stays the first skill tag. */
    @ColumnInfo(defaultValue = "") val otherSkills: Set<DrillCategory> = emptySet(),
    val level: Level? = null,
    @ColumnInfo(defaultValue = "") val formats: Set<DrillFormat> = emptySet(),
)

@Entity(
    tableName = "planned_drill",
    foreignKeys = [ForeignKey(entity = DrillEntity::class, parentColumns = ["id"], childColumns = ["drillId"])],
    indices = [Index("date"), Index("drillId")],
)
data class PlannedDrillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val drillId: Long,
    val position: Int,
    val durationMin: Int?,
    val reps: Int?,
    val notes: String?,
)

@Entity(
    tableName = "assignment",
    primaryKeys = ["traineeId", "date"],
    foreignKeys = [
        ForeignKey(
            entity = TraineeEntity::class,
            parentColumns = ["id"],
            childColumns = ["traineeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("date")],
)
data class AssignmentEntity(
    val traineeId: Long,
    val date: LocalDate,
    /** Excused (sick, school trip): neither trained nor missed. Added in DB version 2. */
    @ColumnInfo(defaultValue = "0") val excused: Boolean = false,
)

@Entity(
    tableName = "training_record",
    foreignKeys = [
        ForeignKey(
            entity = TraineeEntity::class,
            parentColumns = ["id"],
            childColumns = ["traineeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["traineeId", "date"], unique = true), Index("date")],
)
data class TrainingRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val traineeId: Long,
    val date: LocalDate,
    val completedAt: Instant,
)

/**
 * Snapshot of a drill as it was when the session was recorded. [drillId] (DB version 8) points back to the library
 * drill without a foreign key, so the snapshot outlives it; only the skills are ever changed afterwards, when the
 * coach asks.
 */
@Entity(
    tableName = "training_record_drill",
    foreignKeys = [
        ForeignKey(
            entity = TrainingRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["recordId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recordId"), Index("drillId")],
)
data class TrainingRecordDrillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordId: Long,
    val position: Int,
    val drillName: String,
    val category: DrillCategory,
    val durationMin: Int?,
    val reps: Int?,
    /** The drill's other skills when the session was recorded. Added in DB version 5. */
    @ColumnInfo(defaultValue = "") val otherSkills: Set<DrillCategory> = emptySet(),
    /** Added in DB version 8. Older rows were linked by name where only one drill had it. */
    val drillId: Long? = null,
)

/**
 * A video in the clip library. The file itself is in [com.vyvyan.badminton.data.clips.ClipFiles]. Added in DB
 * version 6; version 7 dropped traineeId, so clips belong to no one.
 */
@Entity(tableName = "clip")
data class ClipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val shot: ClipShot,
    val recordedOn: LocalDate,
    val durationMs: Long,
    val sizeBytes: Long,
    val hitMs: Long?,
    val addedAt: Instant,
)

/**
 * What the coach drew on one moment of a clip (DB version 10), stored as text by [SketchCodec]. One row per moment;
 * deleting the clip deletes its drawings.
 */
@Entity(
    tableName = "clip_drawing",
    foreignKeys = [
        ForeignKey(
            entity = ClipEntity::class,
            parentColumns = ["id"],
            childColumns = ["clipId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("clipId")],
)
data class ClipDrawingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val clipId: Long,
    val positionMs: Long,
    val sketches: String,
)

/** Query result: one (trainee, date) pair. */
data class TraineeDateRow(val traineeId: Long, val date: LocalDate)

/** Query result: a planned drill joined with its drill's name and category. */
data class PlannedDrillRow(
    val id: Long,
    val date: LocalDate,
    val drillId: Long,
    val drillName: String,
    val category: DrillCategory,
    val position: Int,
    val durationMin: Int?,
    val reps: Int?,
    val notes: String?,
    val otherSkills: Set<DrillCategory>,
)

data class RecordWithDrills(
    @Embedded val record: TrainingRecordEntity,
    @Relation(parentColumn = "id", entityColumn = "recordId")
    val drills: List<TrainingRecordDrillEntity>,
)

/** A saved tactic on the Tactics tab (DB version 9). Its frames are in [TacticFrameEntity]. */
@Entity(tableName = "tactic_play")
data class TacticPlayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val mode: TacticMode,
    val updatedAt: Instant,
)

/** One frame of a play. The dots and arrows are stored as text by [TacticCodec]. */
@Entity(
    tableName = "tactic_frame",
    foreignKeys = [
        ForeignKey(
            entity = TacticPlayEntity::class,
            parentColumns = ["id"],
            childColumns = ["playId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playId")],
)
data class TacticFrameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playId: Long,
    val position: Int,
    val players: String,
    val shuttle: String,
    val arrows: String,
    val caption: String,
)

data class PlayWithFrames(
    @Embedded val play: TacticPlayEntity,
    @Relation(parentColumn = "id", entityColumn = "playId")
    val frames: List<TacticFrameEntity>,
)
