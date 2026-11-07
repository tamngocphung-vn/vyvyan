package com.vyvyan.badminton.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vyvyan.badminton.data.local.SeedData
import com.vyvyan.badminton.data.local.SeedDatabaseCallback
import com.vyvyan.badminton.data.clips.ClipFiles
import com.vyvyan.badminton.data.local.VyvyanDatabase
import com.vyvyan.badminton.data.repository.RoomDrillRepository
import com.vyvyan.badminton.data.repository.RoomTraineeRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SeedDataTest {

    @Test
    fun newDatabaseStartsWithDefaultDrillsAndVivian() = runTest {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), VyvyanDatabase::class.java)
            .addCallback(SeedDatabaseCallback())
            .build()
        try {
            val drills = RoomDrillRepository(db.drillDao()).observeAll().first()
            assertEquals(SeedData.drills.map { it.name }.sorted(), drills.map { it.name }.sorted())
            assertEquals(10, drills.first { it.name == "Smash" }.defaultDurationMin)

            val trainees = RoomTraineeRepository(db.traineeDao(), db.clipDao(), ClipFiles(ApplicationProvider.getApplicationContext())).observeAll().first()
            assertEquals(listOf("Vivian"), trainees.map { it.name })
            assertEquals("eevee", trainees.single().avatarKey)
        } finally {
            db.close()
        }
    }
}
