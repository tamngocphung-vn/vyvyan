package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.Clip

/**
 * How two clips line up when their marked hits happen together. Offsets are relative to the hit, so 0 is the
 * hit, and the range is only as long as both clips can show.
 */
data class ClipAlignment(val beforeHitMs: Long, val afterHitMs: Long) {
    fun positionIn(hitMs: Long, offsetMs: Long): Long = hitMs + offsetMs.coerceIn(-beforeHitMs, afterHitMs)
}

/** Null until both clips have a marked hit. */
fun clipAlignment(first: Clip, second: Clip): ClipAlignment? {
    val firstHit = first.hitMs ?: return null
    val secondHit = second.hitMs ?: return null
    return ClipAlignment(
        beforeHitMs = minOf(firstHit, secondHit),
        afterHitMs = minOf(first.durationMs - firstHit, second.durationMs - secondHit).coerceAtLeast(0),
    )
}
