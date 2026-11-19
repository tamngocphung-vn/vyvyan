package com.vyvyan.badminton.data

import com.vyvyan.badminton.data.local.TacticCodec
import com.vyvyan.badminton.data.local.toEntity
import com.vyvyan.badminton.data.local.toModel
import com.vyvyan.badminton.domain.model.ArrowKind
import com.vyvyan.badminton.domain.model.CourtArrow
import com.vyvyan.badminton.domain.model.CourtPoint
import com.vyvyan.badminton.domain.model.TacticFrame
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class TacticCodecTest {

    private val frame = TacticFrame(
        players = listOf(CourtPoint(0.5f, 0.85f), CourtPoint(-0.12f, 1.06f)),
        shuttle = CourtPoint(0.25f, 0.1f),
        arrows = listOf(
            CourtArrow(CourtPoint(0.5f, 0.85f), CourtPoint(0.3f, 0.6f), ArrowKind.Move),
            CourtArrow(CourtPoint(0.25f, 0.1f), CourtPoint(0.7f, 0.9f), ArrowKind.Shot),
        ),
        caption = "They clear; A smashes",
    )

    @Test
    fun aFrameComesBackAsItWasSaved() {
        val entity = frame.toEntity(playId = 3, position = 1)
        assertEquals(3L, entity.playId)
        assertEquals(1, entity.position)
        assertEquals(frame, entity.toModel())
    }

    @Test
    fun theTextDoesNotDependOnThePhoneLanguage() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("vi-VN")) // writes 0,5 with a decimal comma
            assertEquals("0.5,0.85", TacticCodec.point(CourtPoint(0.5f, 0.85f)))
            assertEquals(frame, frame.toEntity(1, 0).toModel())
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun noArrowsIsEmptyText() {
        assertEquals("", TacticCodec.arrows(emptyList()))
        assertEquals(emptyList<CourtArrow>(), TacticCodec.arrows(""))
    }
}
