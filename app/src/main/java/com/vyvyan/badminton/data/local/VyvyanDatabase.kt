package com.vyvyan.badminton.data.local

import androidx.room.AutoMigration
import androidx.room.DeleteColumn
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TraineeEntity::class,
        DrillEntity::class,
        PlannedDrillEntity::class,
        AssignmentEntity::class,
        TrainingRecordEntity::class,
        TrainingRecordDrillEntity::class,
        ClipEntity::class,
        ClipDrawingEntity::class,
        TacticPlayEntity::class,
        TacticFrameEntity::class,
    ],
    version = 10,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), // adds assignment.excused (default 0)
        AutoMigration(from = 2, to = 3), // adds trainee.coachNote (null)
        AutoMigration(from = 3, to = 4), // adds drill.otherSkills and formats (empty), level (null)
        AutoMigration(from = 4, to = 5), // adds training_record_drill.otherSkills (empty)
        AutoMigration(from = 5, to = 6), // adds the clip table
        AutoMigration(from = 6, to = 7, spec = VyvyanDatabase.ClipsWithoutTrainee::class), // drops clip.traineeId
        AutoMigration(from = 7, to = 8, spec = VyvyanDatabase.LinkRecordDrills::class), // adds training_record_drill.drillId
        AutoMigration(from = 8, to = 9), // adds the tactic_play and tactic_frame tables
        AutoMigration(from = 9, to = 10), // adds the clip_drawing table
    ],
)
@TypeConverters(Converters::class)
abstract class VyvyanDatabase : RoomDatabase() {
    abstract fun traineeDao(): TraineeDao
    abstract fun drillDao(): DrillDao
    abstract fun planDao(): PlanDao
    abstract fun trainingRecordDao(): TrainingRecordDao
    abstract fun clipDao(): ClipDao
    abstract fun tacticDao(): TacticDao

    /** Clips became a library: every clip stays, without its trainee (and without the cascade on trainee delete). */
    @DeleteColumn(tableName = "clip", columnName = "traineeId")
    class ClipsWithoutTrainee : AutoMigrationSpec

    /**
     * Links sessions saved before version 8 to their drill by name, so their skills can be corrected. A name that
     * several drills share (an archived one and a new one, say) stays unlinked rather than guessed.
     */
    class LinkRecordDrills : AutoMigrationSpec {
        override fun onPostMigrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                UPDATE training_record_drill
                SET drillId = (SELECT d.id FROM drill d WHERE d.name = training_record_drill.drillName)
                WHERE (SELECT COUNT(*) FROM drill d WHERE d.name = training_record_drill.drillName) = 1
                """,
            )
        }
    }
}
