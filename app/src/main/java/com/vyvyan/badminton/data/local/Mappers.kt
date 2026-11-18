package com.vyvyan.badminton.data.local

import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.PlannedDrill
import com.vyvyan.badminton.domain.model.RecordDrill
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.domain.model.TrainingRecord

fun TraineeEntity.toModel() = Trainee(id, name, nickname, birthYear, level, dominantHand, avatarKey, createdAt, coachNote)

fun Trainee.toEntity() = TraineeEntity(id, name, nickname, birthYear, level, dominantHand, avatarKey, createdAt, coachNote)

fun DrillEntity.toModel() = Drill(id, name, category, defaultDurationMin, defaultReps, description, otherSkills, level, formats)

fun Drill.toEntity() = DrillEntity(
    id, name, category, defaultDurationMin, defaultReps, description,
    otherSkills = otherSkills, level = level, formats = formats,
)

fun PlannedDrillRow.toModel() = PlannedDrill(id, date, drillId, drillName, category, position, durationMin, reps, notes, otherSkills)

fun RecordWithDrills.toModel() = TrainingRecord(
    id = record.id,
    traineeId = record.traineeId,
    date = record.date,
    completedAt = record.completedAt,
    drills = drills.sortedBy { it.position }.map { RecordDrill(it.drillName, it.category, it.durationMin, it.reps, it.otherSkills, it.drillId) },
)
