package com.vyvyan.badminton.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StickersTest {

    @Test
    fun `has all 29 stickers`() {
        assertEquals(29, Stickers.all.size)
    }

    @Test
    fun `keys are unique`() {
        val keys = Stickers.all.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun `keys are valid resource-style names`() {
        val pattern = Regex("[a-z][a-z0-9_]*")
        Stickers.all.forEach { assertTrue("bad key ${it.key}", pattern.matches(it.key)) }
    }

    @Test
    fun `known key resolves to its sticker`() {
        assertEquals("raichu", Stickers.fromKey("raichu").key)
    }

    @Test
    fun `unknown or missing key falls back to eevee`() {
        assertEquals(Stickers.fallback, Stickers.fromKey("missingno"))
        assertEquals(Stickers.fallback, Stickers.fromKey(null))
        assertEquals("eevee", Stickers.fallback.key)
    }
}
