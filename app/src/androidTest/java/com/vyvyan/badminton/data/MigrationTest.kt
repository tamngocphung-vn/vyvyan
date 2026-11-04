package com.vyvyan.badminton.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vyvyan.badminton.data.local.VyvyanDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun migrate2To3KeepsTraineesAndHistoryWithNoNote() {
        helper.createDatabase(DB, 2).apply {
            execSQL("INSERT INTO trainee (id, name, nickname, birthYear, level, dominantHand, avatarKey, createdAt) VALUES (1, 'Vivian', 'Vi', 2017, 'Advanced', 'Left', 'eevee', 5)")
            execSQL("INSERT INTO assignment (traineeId, date, excused) VALUES (1, 20400, 1)")
            execSQL("INSERT INTO training_record (id, traineeId, date, completedAt) VALUES (1, 1, 20401, 0)")
            execSQL("INSERT INTO training_record_drill (id, recordId, position, drillName, category, durationMin, reps) VALUES (1, 1, 0, 'Smash', 'Smash', 10, 20)")
            close()
        }

        val db = helper.runMigrationsAndValidate(DB, 3, true)

        db.query("SELECT name, nickname, birthYear, level, dominantHand, avatarKey, createdAt, coachNote FROM trainee").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals("Vivian", c.getString(0))
            assertEquals("Vi", c.getString(1))
            assertEquals(2017, c.getInt(2))
            assertEquals("Advanced", c.getString(3))
            assertEquals("Left", c.getString(4))
            assertEquals("eevee", c.getString(5))
            assertEquals(5L, c.getLong(6))
            assertTrue(c.isNull(7))
        }
        db.query("SELECT excused FROM assignment").use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(0))
        }
        db.query("SELECT drillName, durationMin, reps FROM training_record_drill").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals("Smash", c.getString(0))
            assertEquals(10, c.getInt(1))
            assertEquals(20, c.getInt(2))
        }
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
