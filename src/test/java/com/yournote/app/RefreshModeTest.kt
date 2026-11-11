package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The window must ask for a 120Hz mode explicitly; the picker keeps that safe. */
class RefreshModeTest {

    private fun mode(id: Int, w: Int, h: Int, rate: Float) = RefreshModeInfo(id, w, h, rate)

    @Test
    fun `picks the fastest mode that keeps the resolution`() {
        val modes = listOf(
            mode(1, 1260, 2800, 60f),
            mode(2, 1260, 2800, 90f),
            mode(3, 1260, 2800, 120f)
        )
        assertEquals(3, pickHighRefreshMode(modes, 1260, 2800)?.id)
    }

    @Test
    fun `mode with a different resolution is not used`() {
        val modes = listOf(
            mode(1, 1260, 2800, 60f),
            mode(2, 1440, 3200, 120f)
        )
        assertNull(pickHighRefreshMode(modes, 1260, 2800))
    }

    @Test
    fun `a 60hz panel is left alone`() {
        val modes = listOf(mode(1, 1080, 2400, 60f), mode(2, 1080, 2400, 60f))
        assertNull(pickHighRefreshMode(modes, 1080, 2400))
    }

    @Test
    fun `90hz panel still benefits`() {
        val modes = listOf(mode(1, 1080, 2340, 60f), mode(2, 1080, 2340, 90f))
        assertEquals(2, pickHighRefreshMode(modes, 1080, 2340)?.id)
    }
}
