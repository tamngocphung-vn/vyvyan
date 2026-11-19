package com.vyvyan.badminton.data

import com.vyvyan.badminton.data.local.SketchCodec
import com.vyvyan.badminton.domain.model.Sketch
import com.vyvyan.badminton.domain.model.VideoPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class SketchCodecTest {

    private val a = VideoPoint(0.25f, 0.5f)
    private val b = VideoPoint(0.75f, 0.125f)
    private val c = VideoPoint(1f, 0f)

    @Test
    fun everyKindOfMarkComesBackTheSame() {
        val sketches = listOf(Sketch.Pen(listOf(a, b, c)), Sketch.Arrow(a, b), Sketch.Circle(b, c), Sketch.Angle(a, b, c))
        assertEquals(sketches, SketchCodec.decode(SketchCodec.encode(sketches)))
    }

    @Test
    fun nothingDrawnIsEmptyText() {
        assertEquals("", SketchCodec.encode(emptyList()))
        assertEquals(emptyList<Sketch>(), SketchCodec.decode(""))
    }

    @Test
    fun aMarkThatCannotBeReadIsSkipped() {
        val text = "Star:0.1,0.1|Arrow:0.25,0.5;0.75,0.125|Angle:0.1,0.1"
        assertEquals(listOf(Sketch.Arrow(a, b)), SketchCodec.decode(text))
    }
}
