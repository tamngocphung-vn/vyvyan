package com.vyvyan.badminton.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vyvyan.badminton.data.local.VyvyanDatabase
import com.vyvyan.badminton.domain.model.VideoPoint
import com.vyvyan.badminton.domain.model.Sketch
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.model.ClipDrawing
import com.vyvyan.badminton.data.local.toModel
import com.vyvyan.badminton.data.local.SketchCodec
import com.vyvyan.badminton.data.local.ClipEntity
import com.vyvyan.badminton.data.repository.RoomDrillRepository
import com.vyvyan.badminton.data.repository.RoomPlanRepository
import com.vyvyan.badminton.data.repository.RoomTraineeRepository
import com.vyvyan.badminton.data.repository.RoomTrainingRepository
import com.vyvyan.badminton.domain.AttendanceResult
import com.vyvyan.badminton.domain.CopyWeekUseCase
import com.vyvyan.badminton.domain.SetAttendanceUseCase
import com.vyvyan.badminton.domain.model.Attendance
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.DrillFormat
import com.vyvyan.badminton.domain.model.Level
import com.vyvyan.badminton.domain.model.Trainee
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import com.vyvyan.badminton.data.repository.RoomTacticRepository
import com.vyvyan.badminton.domain.Formation
import com.vyvyan.badminton.domain.model.ArrowKind
import com.vyvyan.badminton.domain.model.CourtArrow
import com.vyvyan.badminton.domain.model.CourtPoint
import com.vyvyan.badminton.domain.model.TacticMode
import com.vyvyan.badminton.domain.model.TacticPlay
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class VyvyanDatabaseTest {

    private val today = LocalDate.of(2026, 11, 10)
    private val clock = Clock.fixed(today.atTime(18, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

    private lateinit var db: VyvyanDatabase
    private lateinit var trainees: RoomTraineeRepository
    private lateinit var drills: RoomDrillRepository
    private lateinit var plans: RoomPlanRepository
    private lateinit var training: RoomTrainingRepository
    private lateinit var setAttendance: SetAttendanceUseCase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), VyvyanDatabase::class.java).build()
        trainees = RoomTraineeRepository(db.traineeDao())
        drills = RoomDrillRepository(db.drillDao())
        plans = RoomPlanRepository(db.planDao())
        training = RoomTrainingRepository(db.trainingRecordDao())
        setAttendance = SetAttendanceUseCase(plans, training, clock)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun markTrained(traineeId: Long, date: LocalDate) =
        setAttendance(traineeId, date, Attendance.Trained)

    private suspend fun newTrainee(name: String = "Vy") =
        trainees.upsert(Trainee(name = name, avatarKey = "eevee", createdAt = Instant.EPOCH))

    private suspend fun newDrill(name: String, category: DrillCategory = DrillCategory.Footwork) =
        drills.upsert(Drill(name = name, category = category))

    @Test
    fun aSessionSavesAllTheDrillsSkillsAndLaterTagChangesDontTouchIt() = runTest {
        val vy = newTrainee()
        val id = drills.upsert(Drill(name = "Smash", category = DrillCategory.Smash, otherSkills = setOf(DrillCategory.Footwork)))
        plans.addDrill(today, id, durationMin = 10, reps = null, notes = null)
        plans.assign(vy, today)

        markTrained(vy, today)
        drills.upsert(Drill(id = id, name = "Smash", category = DrillCategory.Smash))

        val snapshot = training.observeRecords(vy).first().single().drills.single()
        assertEquals(setOf(DrillCategory.Smash, DrillCategory.Footwork), snapshot.skills)
    }

    @Test
    fun pastSkillsChangeOnlyForThatDrillWhenAsked() = runTest {
        val vy = newTrainee()
        val drive = newDrill("Drive", DrillCategory.Drop)
        val drop = newDrill("Drop shot", DrillCategory.Drop)
        plans.addDrill(today, drive, durationMin = 10, reps = null, notes = null)
        plans.addDrill(today, drop, durationMin = 10, reps = null, notes = null)
        plans.assign(vy, today)
        markTrained(vy, today)

        assertEquals(1, training.countSessionsWithDrill(drive))
        training.setPastDrillSkills(drive, DrillCategory.Drive, setOf(DrillCategory.Footwork))

        val saved = training.observeRecords(vy).first().single().drills.associateBy { it.drillName }
        assertEquals(setOf(DrillCategory.Drive, DrillCategory.Footwork), saved.getValue("Drive").skills)
        assertEquals(10, saved.getValue("Drive").durationMin)
        assertEquals(setOf(DrillCategory.Drop), saved.getValue("Drop shot").skills)
    }

    @Test
    fun copyingAWeekWritesDrillsAndTraineesAndKeepsMarksOnTheSourceDay() = runTest {
        val vy = newTrainee("Vy")
        val an = newTrainee("An")
        val clear = newDrill("Clear")
        val smash = newDrill("Smash")
        val source = today.minusWeeks(1)
        plans.addDrill(source, clear, durationMin = 15, reps = 20, notes = "High")
        plans.addDrill(source, smash, durationMin = 10, reps = null, notes = null)
        plans.assign(vy, source)
        plans.assign(an, source)
        markTrained(vy, source)
        setAttendance(an, source, Attendance.Excused)
        val copyWeek = CopyWeekUseCase(plans, drills, training, clock)

        // A planned day is replaced in full, and today's week starts on today in this test.
        plans.addDrill(today, smash, durationMin = 1, reps = null, notes = null)
        assertEquals(1, copyWeek.copy(today, replacePlannedDays = true))

        val copy = plans.getDay(today)
        assertEquals(listOf("Clear", "Smash"), copy.drills.map { it.drillName })
        assertEquals(listOf(15, 10), copy.drills.map { it.durationMin })
        assertEquals("High", copy.drills.first().notes)
        assertEquals(setOf(vy, an), copy.assignedTraineeIds)
        assertTrue(copy.excusedTraineeIds.isEmpty())
        assertFalse(training.isTrained(vy, today))

        // The source week is untouched.
        assertTrue(training.isTrained(vy, source))
        assertEquals(setOf(an), plans.getDay(source).excusedTraineeIds)
    }

    @Test
    fun drillsAreAppendedInOrderAndCanBeReordered() = runTest {
        val a = plans.addDrill(today, newDrill("Shadow"), 10, null, null)
        val b = plans.addDrill(today, newDrill("Smash"), null, 20, "Full power")
        assertEquals(listOf("Shadow", "Smash"), plans.getDay(today).drills.map { it.drillName })

        plans.reorderDrills(today, listOf(b, a))
        val day = plans.getDay(today)
        assertEquals(listOf("Smash", "Shadow"), day.drills.map { it.drillName })
        assertEquals("Full power", day.drills.first().notes)
    }

    @Test
    fun recordSnapshotSurvivesPlanAndLibraryChanges() = runTest {
        val vy = newTrainee()
        val drillId = newDrill("Net kills", DrillCategory.Net)
        val planned = plans.addDrill(today, drillId, 15, null, null)
        plans.assign(vy, today)
        assertEquals(AttendanceResult.Success, markTrained(vy, today))

        drills.upsert(Drill(id = drillId, name = "Renamed", category = DrillCategory.Smash))
        plans.removeDrill(planned)

        val record = training.observeRecords(vy).first().single()
        assertEquals("Net kills", record.drills.single().drillName)
        assertEquals(DrillCategory.Net, record.drills.single().category)
        assertEquals(15, record.drills.single().durationMin)
    }

    @Test
    fun futureDayCannotBeMarkedTrained() = runTest {
        val vy = newTrainee()
        val tomorrow = today.plusDays(1)
        plans.assign(vy, tomorrow)

        assertEquals(AttendanceResult.FutureDate, markTrained(vy, tomorrow))
        assertFalse(training.isTrained(vy, tomorrow))
    }

    @Test
    fun deletingDrillKeepsPastAndTodayButRemovesFuture() = runTest {
        val drillId = newDrill("Clears")
        plans.addDrill(today.minusDays(1), drillId, null, null, null)
        plans.addDrill(today, drillId, null, null, null)
        plans.addDrill(today.plusDays(1), drillId, null, null, null)

        drills.delete(drillId, today)

        assertTrue(drills.observeAll().first().isEmpty())
        assertNull(drills.observe(drillId).first())
        assertEquals(1, plans.getDay(today.minusDays(1)).drills.size)
        assertEquals(1, plans.getDay(today).drills.size)
        assertEquals(0, plans.getDay(today.plusDays(1)).drills.size)
    }

    @Test
    fun unassignRemovesThatDaysRecord() = runTest {
        val vy = newTrainee()
        plans.assign(vy, today)
        markTrained(vy, today)

        plans.unassign(vy, today)

        assertFalse(training.isTrained(vy, today))
        assertTrue(plans.getDay(today).assignedTraineeIds.isEmpty())
    }

    @Test
    fun deletingTraineeCascadesAssignmentsAndRecords() = runTest {
        val vy = newTrainee("Vy")
        val an = newTrainee("An")
        plans.assign(vy, today)
        plans.assign(an, today)
        markTrained(vy, today)
        markTrained(an, today)

        trainees.delete(vy)

        assertEquals(setOf(an), plans.getDay(today).assignedTraineeIds)
        assertEquals(setOf(an), training.observeTrainedTraineeIds(today).first())
        assertTrue(training.observeRecords(vy).first().isEmpty())
        assertEquals(listOf("An"), trainees.observeAll().first().map { it.name })
    }

    @Test
    fun datesByTraineeCoverEveryTrainee() = runTest {
        val vy = newTrainee("Vy")
        val an = newTrainee("An")
        plans.assign(vy, today.minusDays(2))
        plans.assign(vy, today)
        plans.assign(an, today)
        markTrained(vy, today.minusDays(2))

        val assigned = plans.observeAssignedDatesByTrainee().first()
        val trained = training.observeTrainedDatesByTrainee().first()

        assertEquals(setOf(today.minusDays(2), today), assigned.getValue(vy).toSet())
        assertEquals(listOf(today), assigned.getValue(an))
        assertEquals(listOf(today.minusDays(2)), trained.getValue(vy))
        assertNull(trained[an])
    }

    @Test
    fun monthRangeGroupsByDay() = runTest {
        val vy = newTrainee()
        val drillId = newDrill("Serve")
        plans.addDrill(today, drillId, null, null, null)
        plans.assign(vy, today.plusDays(2))

        val range = plans.observeRange(today.withDayOfMonth(1), today.withDayOfMonth(30)).first()

        assertEquals(setOf(today, today.plusDays(2)), range.keys)
        assertEquals(1, range.getValue(today).drills.size)
        assertEquals(setOf(vy), range.getValue(today.plusDays(2)).assignedTraineeIds)
    }

    @Test
    fun excusedIsStoredPerAssignmentAndClearedByTrained() = runTest {
        val vy = newTrainee()
        plans.assign(vy, today)

        assertEquals(AttendanceResult.Success, setAttendance(vy, today, Attendance.Excused))
        assertEquals(setOf(vy), plans.getDay(today).excusedTraineeIds)
        assertEquals(listOf(today), plans.observeExcusedDatesByTrainee().first().getValue(vy))

        setAttendance(vy, today, Attendance.Trained)
        assertTrue(plans.getDay(today).excusedTraineeIds.isEmpty())
        assertTrue(training.isTrained(vy, today))
    }

    @Test
    fun drillTagsSurviveSavingAndLoading() = runTest {
        val id = drills.upsert(
            Drill(
                name = "Jump smash",
                category = DrillCategory.Smash,
                otherSkills = setOf(DrillCategory.Footwork, DrillCategory.Defense),
                level = Level.Intermediate,
                formats = setOf(DrillFormat.Solo, DrillFormat.Doubles),
            ),
        )
        val plain = drills.upsert(Drill(name = "Clear", category = DrillCategory.Clear))

        val saved = drills.observe(id).first()
        assertEquals(setOf(DrillCategory.Smash, DrillCategory.Footwork, DrillCategory.Defense), saved?.skills)
        assertEquals(Level.Intermediate, saved?.level)
        assertEquals(setOf(DrillFormat.Solo, DrillFormat.Doubles), saved?.formats)

        val untagged = drills.observe(plain).first()
        assertEquals(setOf(DrillCategory.Clear), untagged?.skills)
        assertNull(untagged?.level)
        assertTrue(untagged?.formats.orEmpty().isEmpty())
    }

    @Test
    fun aPlayKeepsItsFramesInOrderAndSavingReplacesThem() = runTest {
        val tactics = RoomTacticRepository(db.tacticDao(), clock)
        val serve = Formation.DoublesServe.frame().copy(
            arrows = listOf(CourtArrow(CourtPoint(0.56f, 0.68f), CourtPoint(0.5f, 0.6f), ArrowKind.Move)),
            caption = "Serve short",
        )
        val attack = Formation.DoublesAttack.frame()
        val id = tactics.save(TacticPlay(0, "Serve press", TacticMode.Doubles, listOf(serve, attack), Instant.EPOCH))

        val loaded = tactics.get(id)
        assertEquals(listOf(serve, attack), loaded?.frames)
        assertEquals(Instant.now(clock), loaded?.updatedAt)

        tactics.save(TacticPlay(id, "Serve press", TacticMode.Doubles, listOf(attack), Instant.EPOCH))
        assertEquals(listOf(attack), tactics.get(id)?.frames)
        assertEquals(1, tactics.observeAll().first().size)

        tactics.delete(id)
        assertNull(tactics.get(id))
        db.query("SELECT COUNT(*) FROM tactic_frame", null).use { c -> c.moveToNext(); assertEquals(0, c.getInt(0)) }
    }

    @Test
    fun aClipKeepsOneDrawingPerMomentAndLosesThemWithTheClip() = runTest {
        val clips = db.clipDao()
        val clipId = clips.insert(
            ClipEntity(fileName = "a.mp4", shot = ClipShot.Smash, recordedOn = LocalDate.of(2026, 11, 19), durationMs = 4_000, sizeBytes = 1, hitMs = null, addedAt = Instant.EPOCH),
        )
        val angle = Sketch.Angle(VideoPoint(0.2f, 0.3f), VideoPoint(0.4f, 0.4f), VideoPoint(0.5f, 0.2f))
        val arrow = Sketch.Arrow(VideoPoint(0.1f, 0.1f), VideoPoint(0.9f, 0.9f))
        clips.saveDrawing(clipId, 1_200, SketchCodec.encode(listOf(angle)))
        clips.saveDrawing(clipId, 1_200, SketchCodec.encode(listOf(angle, arrow)))
        clips.saveDrawing(clipId, 2_000, SketchCodec.encode(listOf(arrow)))

        val saved = clips.observeDrawings(clipId).first().map { it.toModel() }
        assertEquals(listOf(ClipDrawing(1_200, listOf(angle, arrow)), ClipDrawing(2_000, listOf(arrow))), saved)

        clips.saveDrawing(clipId, 2_000, "") // nothing left: the moment goes
        assertEquals(1, clips.observeDrawings(clipId).first().size)

        clips.delete(clipId)
        db.query("SELECT COUNT(*) FROM clip_drawing", null).use { c -> c.moveToNext(); assertEquals(0, c.getInt(0)) }
    }
}
