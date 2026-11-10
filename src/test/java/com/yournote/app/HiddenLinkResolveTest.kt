package com.yournote.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regression guard for `[[link]]` resolution after the tap-lag fix.
 *
 * A `[[link]]` to an imported chapter points at a *hidden* note, which never
 * reaches the in-memory list, so resolution has to hit the database. It used
 * to read every chapter body (~1 MB together) just to compare titles; it now
 * reads titles only. This test pins both the behaviour (the link still
 * resolves, hidden or not) and the reason for the speed-up (the title-only
 * read transfers far less text than a full-row read).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HiddenLinkResolveTest : PersistenceHarness() {

    // Titles avoid the real import prefixes (`📚 高性价比人生指南`): Robolectric
    // keeps one database per sandbox, so a chapter matching that prefix would
    // be swept up by ImportRecordsTest's deleteImport assertions.
    private val seeded = mutableListOf<Int>()

    @After
    fun cleanSeeded() {
        seeded.forEach { id -> runCatching { onDatabase { dao.deleteNote(Note(id = id, title = "", content = "")) } } }
        seeded.clear()
    }

    @Test
    fun hiddenChapterStillResolvesAndReadsTitlesOnly() {
        // A full imported book: 16 hidden chapters of a realistic size.
        val chapters = (1..16).map { i ->
            val title = String.format("TESTHIDDEN Link Chapter %02d", i)
            val id = seedNote(title, content = "正文句子。".repeat(2500), hidden = true)
            seeded += id
            title to id
        }
        val target = chapters[7]

        val titleChars = onDatabase { dao.getActiveTitleRows().sumOf { it.title.length } }
        val fullChars = onDatabase {
            dao.getActiveNotesWithHiddenOnce().sumOf { it.title.length + it.content.length }
        }
        println("LINKREAD titleOnly=$titleChars chars  fullRows=$fullChars chars")
        assertTrue(
            "title-only lookup should transfer far less than full rows",
            fullChars > titleChars * 50
        )

        val found = onDatabase { vm.findNoteByTitle(target.first) }
        assertEquals("link must still resolve to the hidden chapter", target.second, found?.id)
        assertTrue("resolved chapter must stay hidden", found!!.hidden)
        assertEquals(12_500, found.content.length)
    }

    @Test
    fun caseInsensitiveFallbackStillWorks() {
        val id = seedNote("My Note Title", content = "body")
        seeded += id
        val found = onDatabase { vm.findNoteByTitle("  my note title  ") }
        assertEquals(id, found?.id)
    }
}
