package com.vyvyan.badminton.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        TraineeEntity::class,
        DrillEntity::class,
        PlannedDrillEntity::class,
        AssignmentEntity::class,
        TrainingRecordEntity::class,
        TrainingRecordDrillEntity::class,
        ClipEntity::class,
    ],
    version = 6,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), // adds assignment.excused (default 0)
        AutoMigration(from = 2, to = 3), // adds trainee.coachNote (null)
        AutoMigration(from = 3, to = 4), // adds drill.otherSkills and formats (empty), level (null)
        AutoMigration(from = 4, to = 5), // adds training_record_drill.otherSkills (empty)
        AutoMigration(from = 5, to = 6), // adds the clip table
    ],
)
@TypeConverters(Converters::class)
abstract class VyvyanDatabase : RoomDatabase() {
    abstract fun traineeDao(): TraineeDao
    abstract fun drillDao(): DrillDao
    abstract fun planDao(): PlanDao
    abstract fun trainingRecordDao(): TrainingRecordDao
    abstract fun clipDao(): ClipDao
}
