package com.yournote.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The "is there an update?" answer now comes from one small manifest request
 * instead of downloading every chapter. These tests pin the comparison rules:
 * a changed, missing or newly published chapter is an update; an extra local
 * chapter alone is not.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BookManifestTest {

    @Test
    fun parsesPublishedHashes() {
        val json = """{"chapters":{"01":"aaa","02":"bbb"}}"""
        val map = ImportSources.parseManifest(json)
        assertTrue(map != null && map.size == 2 && map["01"] == "aaa")
    }

    @Test
    fun rejectsBrokenOrEmptyManifest() {
        assertNull(ImportSources.parseManifest("not json"))
        assertNull(ImportSources.parseManifest("""{"chapters":{}}"""))
        assertNull(ImportSources.parseManifest("""{"other":1}"""))
    }

    @Test
    fun sameHashesMeanNoUpdate() {
        val stored = mapOf("01" to "aaa", "02" to "bbb")
        assertFalse(ImportSources.isUpdatePending(stored, mapOf("01" to "aaa", "02" to "bbb")))
    }

    @Test
    fun changedChapterIsAnUpdate() {
        val stored = mapOf("01" to "aaa", "02" to "bbb")
        assertTrue(ImportSources.isUpdatePending(stored, mapOf("01" to "aaa", "02" to "ccc")))
    }

    @Test
    fun newlyPublishedChapterIsAnUpdate() {
        val stored = mapOf("01" to "aaa")
        assertTrue(ImportSources.isUpdatePending(stored, mapOf("01" to "aaa", "02" to "bbb")))
    }

    @Test
    fun extraLocalChapterAloneIsNotAnUpdate() {
        // Local has a retired chapter the upstream list no longer publishes.
        val stored = mapOf("01" to "aaa", "99" to "zzz")
        assertFalse(ImportSources.isUpdatePending(stored, mapOf("01" to "aaa")))
    }

    @Test
    fun emptyStoredStateCountsAsAnUpdate() {
        assertTrue(ImportSources.isUpdatePending(emptyMap(), mapOf("01" to "aaa")))
    }

    @Test
    fun emptyManifestNeverReportsAnUpdate() {
        assertFalse(ImportSources.isUpdatePending(mapOf("01" to "aaa"), emptyMap()))
    }
}
