package com.vyvyan.badminton.di

import android.content.Context
import androidx.room.Room
import com.vyvyan.badminton.data.local.SeedDatabaseCallback
import com.vyvyan.badminton.data.local.VyvyanDatabase
import com.vyvyan.badminton.data.repository.RoomClipRepository
import com.vyvyan.badminton.data.repository.RoomDrillRepository
import com.vyvyan.badminton.data.repository.RoomPlanRepository
import com.vyvyan.badminton.data.repository.RoomTacticRepository
import com.vyvyan.badminton.data.repository.RoomTraineeRepository
import com.vyvyan.badminton.data.repository.RoomTrainingRepository
import com.vyvyan.badminton.data.settings.SharedPrefsSettingsRepository
import com.vyvyan.badminton.domain.repository.ClipRepository
import com.vyvyan.badminton.domain.repository.DrillRepository
import com.vyvyan.badminton.domain.repository.PlanRepository
import com.vyvyan.badminton.domain.repository.SettingsRepository
import com.vyvyan.badminton.domain.repository.TacticRepository
import com.vyvyan.badminton.domain.repository.TraineeRepository
import com.vyvyan.badminton.domain.repository.TrainingRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): VyvyanDatabase =
        Room.databaseBuilder(context, VyvyanDatabase::class.java, "vyvyan.db")
            .addCallback(SeedDatabaseCallback())
            .build()

    @Provides fun traineeDao(db: VyvyanDatabase) = db.traineeDao()
    @Provides fun drillDao(db: VyvyanDatabase) = db.drillDao()
    @Provides fun planDao(db: VyvyanDatabase) = db.planDao()
    @Provides fun trainingRecordDao(db: VyvyanDatabase) = db.trainingRecordDao()
    @Provides fun clipDao(db: VyvyanDatabase) = db.clipDao()
    @Provides fun tacticDao(db: VyvyanDatabase) = db.tacticDao()

    /** "Today" comes from here everywhere, so tests can pin the date. */
    @Provides fun clock(): Clock = Clock.systemDefaultZone()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun clipRepository(impl: RoomClipRepository): ClipRepository
    @Binds abstract fun traineeRepository(impl: RoomTraineeRepository): TraineeRepository
    @Binds abstract fun drillRepository(impl: RoomDrillRepository): DrillRepository
    @Binds abstract fun planRepository(impl: RoomPlanRepository): PlanRepository
    @Binds abstract fun trainingRepository(impl: RoomTrainingRepository): TrainingRepository
    @Binds abstract fun tacticRepository(impl: RoomTacticRepository): TacticRepository
    @Binds abstract fun settingsRepository(impl: SharedPrefsSettingsRepository): SettingsRepository
}
