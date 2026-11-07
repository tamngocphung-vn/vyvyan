package com.vyvyan.badminton.domain.model

import java.time.LocalDate

/** Stored by name in the database: renaming an entry needs a migration. The coach picks it; it's never guessed. */
enum class ClipShot { Smash, StickSmash, Clear }

/** A trainee's video, kept on this phone. [hitMs] is where the coach marked the moment of the hit. */
data class Clip(
    val id: Long,
    val traineeId: Long,
    val shot: ClipShot,
    val recordedOn: LocalDate,
    val durationMs: Long,
    val sizeBytes: Long,
    val hitMs: Long?,
    val filePath: String,
)
