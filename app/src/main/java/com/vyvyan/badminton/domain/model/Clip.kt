package com.vyvyan.badminton.domain.model

import java.time.LocalDate

/** Stored by name in the database: renaming an entry needs a migration. The coach picks it; it's never guessed. */
enum class ClipShot { Smash, StickSmash, Clear }

/** A video in the coach's clip library, kept on this phone. It belongs to no trainee. [hitMs] is where the coach marked the moment of the hit. */
data class Clip(
    val id: Long,
    val shot: ClipShot,
    val recordedOn: LocalDate,
    val durationMs: Long,
    val sizeBytes: Long,
    val hitMs: Long?,
    val filePath: String,
)
