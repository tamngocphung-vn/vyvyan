package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipShot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ClipAlignmentTest {

    private fun clip(hitMs: Long?, durationMs: Long = 10_000) =
        Clip(1, 1, ClipShot.Smash, LocalDate.of(2026, 11, 7), durationMs, 100, hitMs, "path")

    @Test
    fun `a clip without a marked hit can't be aligned`() {
        assertNull(clipAlignment(clip(null), clip(3_000)))
        assertNull(clipAlignment(clip(3_000), clip(null)))
    }

    @Test
    fun `the range is only what both clips can show`() {
        val alignment = clipAlignment(clip(2_000, durationMs = 12_000), clip(5_000, durationMs = 6_000))

        assertEquals(ClipAlignment(beforeHitMs = 2_000, afterHitMs = 1_000), alignment)
    }

    @Test
    fun `offset zero is the hit in each clip`() {
        val alignment = ClipAlignment(beforeHitMs = 2_000, afterHitMs = 1_000)

        assertEquals(2_000, alignment.positionIn(2_000, 0))
        assertEquals(5_000, alignment.positionIn(5_000, 0))
        assertEquals(4_500, alignment.positionIn(5_000, -500))
    }

    @Test
    fun `offsets stay inside the range`() {
        val alignment = ClipAlignment(beforeHitMs = 2_000, afterHitMs = 1_000)

        assertEquals(0, alignment.positionIn(2_000, -9_000))
        assertEquals(6_000, alignment.positionIn(5_000, 9_000))
    }

    @Test
    fun `a hit marked at the very end leaves nothing after it`() {
        assertEquals(0L, clipAlignment(clip(10_000), clip(5_000))?.afterHitMs)
    }
}
