package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StableIdsTest {

    private val uuidRegex =
        Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")

    @Test
    fun sameSeedYieldsSameUuid() {
        val a = StableIds.uuid("yn:guide:guide-zh:1")
        val b = StableIds.uuid("yn:guide:guide-zh:1")
        assertEquals(a, b)
    }

    @Test
    fun differentSeedYieldsDifferentUuid() {
        val a = StableIds.uuid("yn:guide:guide-zh:1")
        val b = StableIds.uuid("yn:guide:guide-zh:2")
        assertNotEquals(a, b)
    }

    @Test
    fun englishEditionIsDistinctFromChinese() {
        val zh = StableIds.uuid("yn:guide:guide:1")
        val en = StableIds.uuid("yn:guide:guide-en:1")
        assertNotEquals(zh, en)
    }

    @Test
    fun matchesUuidFormatAndVersion() {
        val id = StableIds.uuid("yn:url:https://example.com/x")
        assertTrue(uuidRegex.matches(id))
        // Version nibble = 5 (name-based), variant = 10xx.
        assertEquals('5', id[14])
        assertTrue(id[19] in "89ab")
    }
}
