package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfHealTest {

    private fun winner(uuid: String, conflictOf: String = "") = Note(
        uuid = uuid,
        title = "笔记",
        content = "正文",
        conflict = true,
        conflictOf = conflictOf
    )

    private fun copy(uuid: String, winner: String, trashed: Boolean = false) = Note(
        uuid = uuid,
        title = "笔记",
        content = "正文",
        conflict = true,
        conflictOf = winner,
        deletedAt = if (trashed) 123L else null
    )

    @Test
    fun `winner with an active copy is left alone`() {
        val local = listOf(winner("w1"), copy("c1", "w1"))
        assertTrue(SelfHeal.findStaleWinners(local).isEmpty())
    }

    @Test
    fun `winner whose copy is gone is resolved`() {
        val local = listOf(winner("w2"), copy("c2", "w2", trashed = true))
        val stale = SelfHeal.findStaleWinners(local)
        assertEquals(1, stale.size)
        assertEquals("w2", stale.first().uuid)
    }

    @Test
    fun `retained losing copies are never returned as winners`() {
        val local = listOf(copy("c1", "w1", trashed = true))
        assertTrue(SelfHeal.findStaleWinners(local).isEmpty())
    }
}
