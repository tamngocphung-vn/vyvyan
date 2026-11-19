package com.vyvyan.badminton.domain

import com.vyvyan.badminton.domain.model.ClipDrawing
import com.vyvyan.badminton.domain.model.Sketch
import com.vyvyan.badminton.domain.model.VideoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClipSketchesTest {

    private val arrow = Sketch.Arrow(VideoPoint(0f, 0f), VideoPoint(1f, 1f))
    private val drawings = listOf(ClipDrawing(1_000, listOf(arrow)), ClipDrawing(2_000, listOf(arrow)))

    @Test
    fun aDrawingShowsAnywhereInsideItsFrame() {
        assertEquals(1_000L, drawings.near(1_016, 16)?.positionMs)
        assertEquals(1_000L, drawings.near(984, 16)?.positionMs)
        assertNull(drawings.near(1_017, 16))
    }

    @Test
    fun playingStopsAtTheFirstDrawingPassedButNotTheOneItStartedOn() {
        assertEquals(1_000L, drawings.firstPassed(900, 2_500)?.positionMs)
        assertEquals(2_000L, drawings.firstPassed(1_000, 2_500)?.positionMs)
        assertNull(drawings.firstPassed(1_000, 1_900))
    }

    @Test
    fun aRightAngleOnASquareVideo() {
        val angle = Sketch.Angle(VideoPoint(0.5f, 0.2f), VideoPoint(0.5f, 0.5f), VideoPoint(0.8f, 0.5f))
        assertEquals(90, angle.degrees(1f))
    }

    @Test
    fun theAngleIsMeasuredOnTheRealPictureNotTheStretchedOne() {
        // On a 16:9 video, 0.1 across is as long as 0.178 down: these lines are 45° apart on screen, not the 61° of the raw numbers.
        val angle = Sketch.Angle(VideoPoint(0.6f, 0.5f), VideoPoint(0.5f, 0.5f), VideoPoint(0.6f, 0.5f - 0.1f * 16 / 9))
        assertEquals(45, angle.degrees(16f / 9))
    }

    @Test
    fun aStraightArmIs180AndPointsOnTopOfEachOtherHaveNoAngle() {
        assertEquals(180, Sketch.Angle(VideoPoint(0f, 0.5f), VideoPoint(0.5f, 0.5f), VideoPoint(1f, 0.5f)).degrees(1f))
        assertNull(Sketch.Angle(VideoPoint(0.5f, 0.5f), VideoPoint(0.5f, 0.5f), VideoPoint(1f, 0.5f)).degrees(1f))
    }
}
