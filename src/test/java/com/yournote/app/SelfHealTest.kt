package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfHealTest {

    private fun winner(uuid: String) = Note(
        uuid = uuid,
        title = "笔记",
        content = "正文",
        conflict = true,
        conflictOf = ""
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
    fun `legacy losers are copies linked to a winner`() {
        val local = listOf(winner("w1"), copy("c1", "w1"))
        val losers = SelfHeal.legacyLosers(local)
        assertEquals(1, losers.size)
        assertEquals("c1", losers.first().uuid)
    }

    @Test
    fun `stale winners are conflict-marked notes without a linked copy`() {
        val local = listOf(winner("w1"), copy("c1", "w1"))
        val winners = SelfHeal.staleWinners(local)
        assertEquals(1, winners.size)
        assertEquals("w1", winners.first().uuid)
    }

    @Test
    fun `already-trashed losers still count as legacy losers`() {
        val local = listOf(copy("c1", "w1", trashed = true))
        assertEquals(1, SelfHeal.legacyLosers(local).size)
        assertTrue(SelfHeal.staleWinners(local).isEmpty())
    }
}
