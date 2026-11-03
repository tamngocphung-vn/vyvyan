package com.vyvyan.badminton.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vyvyan.badminton.data.local.VyvyanDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Every schema change must keep existing data: training history can't be recreated. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), VyvyanDatabase::class.java)

    @Test
    fun migrate1To2KeepsAssignmentsAndAddsExcusedFalse() {
        helper.createDatabase(DB, 1).apply {
            execSQL("INSERT INTO trainee (id, name, nickname, birthYear, level, dominantHand, avatarKey, createdAt) VALUES (1, 'Vivian', NULL, NULL, 'Beginner', 'Right', 'eevee', 0)")
            execSQL("INSERT INTO assignment (traineeId, date) VALUES (1, 20400)")
            execSQL("INSERT INTO training_record (id, traineeId, date, completedAt) VALUES (1, 1, 20400, 0)")
            close()
        }

        val db = helper.runMigrationsAndValidate(DB, 2, true)

        db.query("SELECT traineeId, date, excused FROM assignment").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals(1L, c.getLong(0))
            assertEquals(20400L, c.getLong(1))
            assertEquals(0, c.getInt(2))
        }
        db.query("SELECT COUNT(*) FROM training_record").use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(0))
        }
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
