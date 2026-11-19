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

    @Test
    fun migrate3To4KeepsDrillsAndHistoryWithNoNewTags() {
        helper.createDatabase(DB, 3).apply {
            execSQL("INSERT INTO trainee (id, name, level, dominantHand, avatarKey, createdAt, coachNote) VALUES (1, 'Vivian', 'Beginner', 'Right', 'eevee', 5, 'Great footwork')")
            execSQL("INSERT INTO drill (id, name, category, defaultDurationMin, defaultReps, description, archived) VALUES (1, 'Smash', 'Smash', 10, 20, 'Steep', 0)")
            execSQL("INSERT INTO drill (id, name, category, archived) VALUES (2, 'Old drill', 'Clear', 1)")
            execSQL("INSERT INTO planned_drill (id, date, drillId, position) VALUES (1, 20400, 1, 0)")
            execSQL("INSERT INTO training_record (id, traineeId, date, completedAt) VALUES (1, 1, 20400, 0)")
            execSQL("INSERT INTO training_record_drill (id, recordId, position, drillName, category, durationMin) VALUES (1, 1, 0, 'Smash', 'Smash', 10)")
            close()
        }

        val db = helper.runMigrationsAndValidate(DB, 4, true)

        db.query("SELECT name, category, defaultDurationMin, defaultReps, description, archived, otherSkills, level, formats FROM drill ORDER BY id").use { c ->
            assertEquals(2, c.count)
            c.moveToFirst()
            assertEquals("Smash", c.getString(0))
            assertEquals("Smash", c.getString(1))
            assertEquals(10, c.getInt(2))
            assertEquals(20, c.getInt(3))
            assertEquals("Steep", c.getString(4))
            assertEquals(0, c.getInt(5))
            assertEquals("", c.getString(6))
            assertTrue(c.isNull(7))
            assertEquals("", c.getString(8))
            c.moveToNext()
            assertEquals(1, c.getInt(5)) // deleted drills stay deleted
        }
        db.query("SELECT coachNote FROM trainee").use { c ->
            c.moveToFirst()
            assertEquals("Great footwork", c.getString(0))
        }
        db.query("SELECT drillName FROM training_record_drill").use { c ->
            c.moveToFirst()
            assertEquals("Smash", c.getString(0))
        }
        db.query("SELECT COUNT(*) FROM planned_drill").use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(0))
        }
    }

    @Test
    fun migrate4To5KeepsHistoryWithNoExtraSkills() {
        helper.createDatabase(DB, 4).apply {
            execSQL("INSERT INTO trainee (id, name, level, dominantHand, avatarKey, createdAt) VALUES (1, 'Vivian', 'Beginner', 'Right', 'eevee', 5)")
            execSQL("INSERT INTO drill (id, name, category, archived, otherSkills, formats) VALUES (1, 'Smash', 'Smash', 0, 'Footwork', '')")
            execSQL("INSERT INTO training_record (id, traineeId, date, completedAt) VALUES (1, 1, 20400, 0)")
            execSQL("INSERT INTO training_record_drill (id, recordId, position, drillName, category, durationMin, reps) VALUES (1, 1, 0, 'Smash', 'Smash', 10, 20)")
            close()
        }

        val db = helper.runMigrationsAndValidate(DB, 5, true)

        db.query("SELECT drillName, category, durationMin, reps, otherSkills FROM training_record_drill").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals("Smash", c.getString(0))
            assertEquals("Smash", c.getString(1))
            assertEquals(10, c.getInt(2))
            assertEquals(20, c.getInt(3))
            assertEquals("", c.getString(4)) // history stays as it was recorded
        }
        db.query("SELECT otherSkills FROM drill").use { c ->
            c.moveToFirst()
            assertEquals("Footwork", c.getString(0))
        }
    }

    @Test
    fun migrate5To6AddsAnEmptyClipTableAndKeepsEverythingElse() {
        helper.createDatabase(DB, 5).apply {
            execSQL("INSERT INTO trainee (id, name, level, dominantHand, avatarKey, createdAt) VALUES (1, 'Vivian', 'Beginner', 'Right', 'eevee', 5)")
            execSQL("INSERT INTO training_record (id, traineeId, date, completedAt) VALUES (1, 1, 20400, 0)")
            execSQL("INSERT INTO training_record_drill (id, recordId, position, drillName, category, durationMin, otherSkills) VALUES (1, 1, 0, 'Smash', 'Smash', 10, 'Footwork')")
            close()
        }

        val db = helper.runMigrationsAndValidate(DB, 6, true)

        db.query("SELECT COUNT(*) FROM clip").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
        }
        db.query("SELECT drillName, otherSkills FROM training_record_drill").use { c ->
            c.moveToFirst()
            assertEquals("Smash", c.getString(0))
            assertEquals("Footwork", c.getString(1))
        }
        db.query("SELECT name FROM trainee").use { c ->
            c.moveToFirst()
            assertEquals("Vivian", c.getString(0))
        }
    }

    @Test
    fun migrate6To7KeepsEveryClipWithoutItsTrainee() {
        helper.createDatabase(DB, 6).apply {
            execSQL("INSERT INTO trainee (id, name, level, dominantHand, avatarKey, createdAt) VALUES (1, 'Vivian', 'Beginner', 'Right', 'eevee', 5)")
            execSQL(
                "INSERT INTO clip (id, traineeId, fileName, shot, recordedOn, durationMs, sizeBytes, hitMs, addedAt) " +
                    "VALUES (3, 1, 'a.mp4', 'StickSmash', 20400, 12000, 2000000, 6200, 7)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(DB, 7, true)

        db.query("SELECT id, fileName, shot, recordedOn, durationMs, sizeBytes, hitMs, addedAt FROM clip").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals(3L, c.getLong(0))
            assertEquals("a.mp4", c.getString(1))
            assertEquals("StickSmash", c.getString(2))
            assertEquals(20400L, c.getLong(3))
            assertEquals(12000L, c.getLong(4))
            assertEquals(2000000L, c.getLong(5))
            assertEquals(6200L, c.getLong(6))
            assertEquals(7L, c.getLong(7))
        }
        // Deleting the trainee no longer takes the clip with it.
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("DELETE FROM trainee WHERE id = 1")
        db.query("SELECT COUNT(*) FROM clip").use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(0))
        }
    }

    @Test
    fun migrate7To8LinksPastDrillsByNameOnlyWhenTheNameIsUnique() {
        helper.createDatabase(DB, 7).apply {
            execSQL("INSERT INTO trainee (id, name, level, dominantHand, avatarKey, createdAt) VALUES (1, 'Vivian', 'Beginner', 'Right', 'eevee', 5)")
            execSQL("INSERT INTO drill (id, name, category, archived, otherSkills, formats) VALUES (5, 'Drive', 'Drop', 0, '', '')")
            execSQL("INSERT INTO drill (id, name, category, archived, otherSkills, formats) VALUES (6, 'Clear', 'Clear', 1, '', '')")
            execSQL("INSERT INTO drill (id, name, category, archived, otherSkills, formats) VALUES (7, 'Clear', 'Clear', 0, '', '')")
            execSQL("INSERT INTO training_record (id, traineeId, date, completedAt) VALUES (1, 1, 20400, 0)")
            execSQL("INSERT INTO training_record_drill (id, recordId, position, drillName, category, durationMin, otherSkills) VALUES (1, 1, 0, 'Drive', 'Drop', 10, '')")
            execSQL("INSERT INTO training_record_drill (id, recordId, position, drillName, category, durationMin, otherSkills) VALUES (2, 1, 1, 'Clear', 'Clear', 15, '')")
            execSQL("INSERT INTO training_record_drill (id, recordId, position, drillName, category, durationMin, otherSkills) VALUES (3, 1, 2, 'Gone', 'Smash', 5, '')")
            close()
        }

        val db = helper.runMigrationsAndValidate(DB, 8, true)

        db.query("SELECT id, drillId, drillName, category, durationMin FROM training_record_drill ORDER BY id").use { c ->
            c.moveToNext()
            assertEquals(5L, c.getLong(1)) // one drill named Drive
            assertEquals("Drop", c.getString(3))
            assertEquals(10, c.getInt(4))
            c.moveToNext()
            assertTrue(c.isNull(1)) // two drills named Clear: not guessed
            c.moveToNext()
            assertTrue(c.isNull(1)) // no drill by that name
        }
    }

    @Test
    fun migrate8To9AddsEmptyTacticsAndKeepsHistory() {
        helper.createDatabase(DB, 8).apply {
            execSQL("INSERT INTO trainee (id, name, level, dominantHand, avatarKey, createdAt) VALUES (1, 'Vivian', 'Beginner', 'Right', 'eevee', 5)")
            execSQL("INSERT INTO training_record (id, traineeId, date, completedAt) VALUES (1, 1, 20400, 0)")
            execSQL("INSERT INTO training_record_drill (id, recordId, position, drillName, category, durationMin, otherSkills, drillId) VALUES (1, 1, 0, 'Clear', 'Clear', 15, '', 2)")
            close()
        }

        val db = helper.runMigrationsAndValidate(DB, 9, true)

        db.query("SELECT COUNT(*) FROM tactic_play").use { c -> c.moveToNext(); assertEquals(0, c.getInt(0)) }
        db.query("SELECT drillName, durationMin, drillId FROM training_record_drill").use { c ->
            c.moveToNext()
            assertEquals("Clear", c.getString(0))
            assertEquals(15, c.getInt(1))
            assertEquals(2L, c.getLong(2))
        }
    }

    @Test
    fun migrate9To10AddsClipDrawingsAndKeepsClipsAndPlays() {
        helper.createDatabase(DB, 9).apply {
            execSQL("INSERT INTO clip (id, fileName, shot, recordedOn, durationMs, sizeBytes, hitMs, addedAt) VALUES (1, 'a.mp4', 'Smash', 20400, 4000, 10, 1200, 0)")
            execSQL("INSERT INTO tactic_play (id, name, mode, updatedAt) VALUES (1, 'Serve press', 'Doubles', 0)")
            close()
        }

        val db = helper.runMigrationsAndValidate(DB, 10, true)

        db.query("SELECT COUNT(*) FROM clip_drawing").use { c -> c.moveToNext(); assertEquals(0, c.getInt(0)) }
        db.query("SELECT fileName, hitMs FROM clip").use { c ->
            c.moveToNext()
            assertEquals("a.mp4", c.getString(0))
            assertEquals(1200L, c.getLong(1))
        }
        db.query("SELECT name FROM tactic_play").use { c -> c.moveToNext(); assertEquals("Serve press", c.getString(0)) }
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
