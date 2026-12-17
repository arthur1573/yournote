package com.yournote.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Settings import row relies on two things this class pins down:
 *  progress ticks are actually emitted in order, and "has this been imported
 *  before" can be answered without scanning the note list. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ImportProgressTest {

    private lateinit var ctx: Context

    @Before
    fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        ctx.getSharedPreferences("yournote_imports", Context.MODE_PRIVATE).edit().clear().commit()
        wipeNotes()
    }

    /** Robolectric keeps the note database for the whole JVM run, so a real
     *  import here would leak the imported notes into unrelated test classes. */
    @After
    fun tearDown() = wipeNotes()

    private fun wipeNotes() = runBlocking {
        val dao = AppDatabase.getDatabase(ctx).noteDao()
        dao.getAllNotesRaw().forEach { dao.deleteNote(it) }
    }

    /** Chapters in the bundled guide list, tracked instead of a hard-coded number. */
    private fun chapterCount(): Int {
        val text = ctx.assets.open("guide_full.json").bufferedReader().use { it.readText() }
        return JSONObject(text).getJSONArray("chapters").length()
    }

    @Test
    fun `import reports chapters then write then done`() = runTest {
        val src = BookFixture.source(ctx)
        val events = mutableListOf<ImportSources.ImportProgress>()
        val result = ImportSources.import(src, ctx, zh = true) { events += it }

        assertTrue("import should succeed", result is ImportSources.ImportResult.Ok)
        assertTrue("progress must be reported", events.isNotEmpty())
        assertEquals(ImportSources.Phase.CHAPTERS, events.first().phase)
        assertEquals(0, events.first().current)
        assertEquals(chapterCount(), events.first().total)

        val chapters = events.filter { it.phase == ImportSources.Phase.CHAPTERS }
        assertEquals("one tick per chapter", chapterCount(), chapters.size)
        assertEquals(chapterCount() - 1, chapters.last().current)

        assertEquals(ImportSources.Phase.WRITE, events[events.size - 2].phase)
        assertEquals(ImportSources.Phase.DONE, events.last().phase)
        assertEquals(1.0f, progressFractionOf(events.last()), 0.001f)
    }

    @Test
    fun `hasImportedOnce flips after the first import`() = runTest {
        val src = BookFixture.source(ctx)
        assertFalse(ImportSources.hasImportedOnce(ctx, src.id))
        // force=true: another test method may already have written the notes
        // into the shared Robolectric database, and "exists" would skip the
        // sync metadata write this case is checking.
        ImportSources.import(src, ctx, zh = true, force = true)
        assertTrue("sync metadata must mark the source as imported",
            ImportSources.hasImportedOnce(ctx, src.id))
    }

    @Test
    fun `asset signature is stable and non blank`() {
        val src = ImportSources.load(ctx).first()
        val a = ImportSources.assetSignature(ctx, src)
        val b = ImportSources.assetSignature(ctx, src)
        assertNotNull(a)
        assertEquals(64, a!!.length)
        assertEquals(a, b)
    }

    /** Mirrors the fraction the Settings screen derives from a phase tick. */
    private fun progressFractionOf(p: ImportSources.ImportProgress): Float = when (p.phase) {
        ImportSources.Phase.FETCH -> 0.05f
        ImportSources.Phase.FORMAT -> 0.12f
        ImportSources.Phase.CHAPTERS ->
            if (p.total <= 0) 0.5f else 0.12f + 0.78f * ((p.current + 1).toFloat() / p.total)
        ImportSources.Phase.WRITE -> 0.92f
        ImportSources.Phase.DONE -> 1f
    }
}
