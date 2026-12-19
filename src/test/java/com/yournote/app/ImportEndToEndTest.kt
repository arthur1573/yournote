package com.yournote.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * End-to-end import behaviour against the real bundled source and the real
 * database — the parts the Settings row depends on and that regressed before:
 *  - a fresh import creates the TOC plus every chapter, chapters hidden;
 *  - deleting the import clears the notes AND the record;
 *  - importing again right after a delete actually runs (the "点击导入没反应"
 *    complaint), instead of short-circuiting on a stale "already imported";
 *  - a forced re-import refreshes in place without multiplying notes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ImportEndToEndTest {

    private lateinit var ctx: Context

    private val dao get() = AppDatabase.getDatabase(ctx).noteDao()

    @Before
    fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        ctx.getSharedPreferences("yournote_imports", Context.MODE_PRIVATE).edit().clear().commit()
        wipeNotes()
    }

    @After
    fun tearDown() = wipeNotes()

    private fun wipeNotes() = runBlocking {
        dao.getAllNotesRaw().forEach { dao.deleteNote(it) }
    }

    private fun titles(): List<String> = runBlocking {
        dao.getActiveNotesWithHiddenOnce().mapNotNull {
            runCatching { E2eeManager.decryptText(it.title) }.getOrNull()
        }
    }

    private fun guide() = BookFixture.source(ctx)

    /** Number of chapters in the bundled guide list, so assertions track the
     *  upstream chapter count instead of a hard-coded number. */
    private fun chapterCount(): Int {
        val text = ctx.assets.open("guide_full.json").bufferedReader().use { it.readText() }
        return JSONObject(text).getJSONArray("chapters").length()
    }

    @Test
    fun `fresh import creates the toc and every chapter`() = runTest {
        val src = guide()
        val result = ImportSources.import(src, ctx, zh = true)

        assertTrue("first import must succeed, got $result", result is ImportSources.ImportResult.Ok)
        val titles = titles()
        assertTrue("TOC note must exist", titles.contains(ImportSources.GUIDE_TOC_TITLE))

        val chapters = titles.filter { it.startsWith(ImportSources.CHAPTER_TITLE_PREFIX) }
        assertEquals("one note per chapter", chapterCount(), chapters.size)
        assertEquals("TOC + chapters, and nothing else", chapterCount() + 1, titles.size)

        // Chapters are stored but hidden: they must not pollute the note list.
        val hidden = runBlocking {
            dao.getActiveNotesWithHiddenOnce().filter { it.hidden }.mapNotNull {
                runCatching { E2eeManager.decryptText(it.title) }.getOrNull()
            }
        }
        assertEquals("all chapters hidden", chapterCount(), hidden.size)
        assertFalse("TOC stays visible", hidden.contains(ImportSources.GUIDE_TOC_TITLE))
    }

    @Test
    fun `delete clears the notes and the record`() = runTest {
        val src = guide()
        ImportSources.import(src, ctx, zh = true)
        val record = ImportSources.getImportRecords(ctx).first { it.sourceId == src.id }

        val deleted = ImportSources.deleteImport(ctx, record)

        assertEquals("delete must remove the TOC and its chapters", chapterCount() + 1, deleted)
        assertEquals(0, titles().size)
        assertTrue(
            "record must be gone",
            ImportSources.getImportRecords(ctx).none { it.sourceId == src.id }
        )
        assertFalse("hasImportedOnce must reset", ImportSources.hasImportedOnce(ctx, src.id))
    }

    /** The reported bug: delete an import, tap import again, nothing happens. */
    @Test
    fun `import right after a delete runs again`() = runTest {
        val src = guide()
        ImportSources.import(src, ctx, zh = true)
        val record = ImportSources.getImportRecords(ctx).first { it.sourceId == src.id }
        ImportSources.deleteImport(ctx, record)
        assertEquals("nothing left to re-import into", 0, titles().size)

        // This is exactly what Settings does: force = alreadyImported, which
        // is false again after the delete.
        val force = ImportSources.hasImportedOnce(ctx, src.id)
        val events = mutableListOf<ImportSources.ImportProgress>()
        val result = ImportSources.import(src, ctx, zh = true, force = force) { events += it }

        assertTrue("re-import must actually run, got $result", result is ImportSources.ImportResult.Ok)
        assertEquals("all notes back", chapterCount() + 1, titles().size)
        assertTrue("TOC back", titles().contains(ImportSources.GUIDE_TOC_TITLE))
        assertEquals("progress must reach DONE", ImportSources.Phase.DONE, events.last().phase)
        assertTrue("record written again", ImportSources.hasImportedOnce(ctx, src.id))
        assertNotNull(
            "import must be listed again",
            ImportSources.getImportRecords(ctx).firstOrNull { it.sourceId == src.id }
        )
    }

    @Test
    fun `forced re-import refreshes in place instead of duplicating`() = runTest {
        val src = guide()
        ImportSources.import(src, ctx, zh = true)
        val firstIds = runBlocking {
            dao.getActiveNotesWithHiddenOnce()
                .map { it.id to E2eeManager.decryptText(it.title) }
        }

        ImportSources.import(src, ctx, zh = true, force = true)

        assertEquals("no extra notes", chapterCount() + 1, titles().size)
        val second = runBlocking {
            dao.getActiveNotesWithHiddenOnce()
                .map { it.id to E2eeManager.decryptText(it.title) }
        }
        assertEquals("same note rows are reused, not recreated", firstIds.toSet(), second.toSet())
    }

    /**
     * The reported bug: the guide is auto-imported in the background on launch
     * and the user taps "导入" before that download finishes. Both runs used to
     * read an empty table and both wrote a TOC note + the same chapters,
     * so the list showed two identical "人生指南" notes.
     */
    @Test
    fun `a launch import racing a manual import still leaves one copy`() = runTest {
        val src = guide()
        val results = coroutineScope {
            listOf(
                async { ImportSources.import(src, ctx, zh = true) },
                async { ImportSources.import(src, ctx, zh = true, force = false) }
            ).awaitAll()
        }

        assertTrue(
            "one run must import, the other must report Exists: $results",
            results.any { it is ImportSources.ImportResult.Ok } &&
                results.any { it is ImportSources.ImportResult.Exists }
        )
        val titles = titles()
        assertEquals("exactly one TOC note", 1, titles.count { it == ImportSources.GUIDE_TOC_TITLE })
        assertEquals(
            "exactly one note per chapter",
            chapterCount(),
            titles.filter { it.startsWith(ImportSources.CHAPTER_TITLE_PREFIX) }.size
        )
        assertEquals("TOC + chapters, no copies", chapterCount() + 1, titles.size)
    }

    /** Installations already hit by the race get repaired, not just prevented. */
    @Test
    fun `dedupe folds copied guide notes back into one`() = runTest {
        val src = guide()
        ImportSources.import(src, ctx, zh = true)
        val now = System.currentTimeMillis()
        repeat(2) {
            dao.insertNote(
                Note(
                    title = E2eeManager.encryptText(ImportSources.GUIDE_TOC_TITLE),
                    content = E2eeManager.encryptText("copy"),
                    timestamp = now,
                    createdAt = now,
                    updatedAt = now,
                    uuid = java.util.UUID.randomUUID().toString()
                )
            )
        }
        assertEquals(
            "three TOC rows before the repair",
            3,
            titles().count { it == ImportSources.GUIDE_TOC_TITLE }
        )

        ImportSources.dedupeGuideNotes(ctx)

        assertEquals(
            "one TOC row after the repair",
            1,
            titles().count { it == ImportSources.GUIDE_TOC_TITLE }
        )
        assertEquals("chapters untouched", chapterCount(), titles().count {
            it.startsWith(ImportSources.CHAPTER_TITLE_PREFIX)
        })
    }

    @Test
    fun `second import without force reports exists`() = runTest {
        val src = guide()
        ImportSources.import(src, ctx, zh = true)
        val result = ImportSources.import(src, ctx, zh = true, force = false)
        assertTrue("must not duplicate silently", result is ImportSources.ImportResult.Exists)
        assertEquals("still TOC + chapters", chapterCount() + 1, titles().size)
    }

    @Test
    fun `sync refreshes toc body and drops retired chapters`() = runTest {
        val src = guide()
        ImportSources.import(src, ctx, zh = true)
        val rec = ImportSources.getImportRecords(ctx).first { it.sourceId == src.id }

        // 旧安装：TOC 还停在旧清单，另有一章上游已废弃。
        val now = System.currentTimeMillis()
        dao.insertNote(
            Note(
                title = E2eeManager.encryptText("📚 高性价比人生指南·99 已废弃章节"),
                content = E2eeManager.encryptText("old"),
                timestamp = now, createdAt = now, updatedAt = now,
                uuid = java.util.UUID.randomUUID().toString(), hidden = true
            )
        )
        val toc = dao.getActiveNotesWithHiddenOnce().first {
            runCatching { E2eeManager.decryptText(it.title) }.getOrNull() == ImportSources.GUIDE_TOC_TITLE
        }
        dao.updateNote(
            toc.copy(content = E2eeManager.encryptText("高性价比人生指南 · 完整版（34 章）\n\n[[旧链接]]"))
        )

        val out = ImportSources.syncImport(ctx, rec, zh = true)
        assertTrue("sync must run, got $out", out is ImportSources.SyncOutcome.Done)

        val active = dao.getActiveNotesWithHiddenOnce().mapNotNull {
            runCatching { E2eeManager.decryptText(it.title) }.getOrNull()
        }
        assertFalse("retired chapter removed", active.any { it.contains("99") })

        val tocAfter = dao.getActiveNotesWithHiddenOnce().first {
            runCatching { E2eeManager.decryptText(it.title) }.getOrNull() == ImportSources.GUIDE_TOC_TITLE
        }
        val body = E2eeManager.decryptText(tocAfter.content)
        assertTrue("toc refreshed to current chapter count", body.contains("（${chapterCount()} 章）"))
        assertTrue("last chapter link present", body.contains("·${chapterCount()} "))
        assertFalse("stale placeholder gone", body.contains("旧链接"))
    }

    @Test
    fun `checkForUpdate flags bundled-missing chapter when upstream unreachable`() = runTest {
        val src = guide()
        ImportSources.import(src, ctx, zh = true)
        // 模拟旧安装：本地只认到前 34 章，内置快照已是最新。
        val oldHashes = ImportSources.readSyncMeta(ctx, src.id).chapterHashes
            .filterKeys { it != chapterCount().toString() }
        ImportSources.writeSyncMeta(
            ctx, ImportSources.SyncMeta(sourceId = src.id, lastCheckAt = 0L, chapterHashes = oldHashes)
        )
        val pending = ImportSources.checkForUpdate(ctx, src.id, minGapMs = 0L)
        assertTrue("bundled snapshot must expose the missing chapter", pending)
    }

    /**
     * The TOC body can lag while the chapter-hash book already lists every
     * chapter: the hash-set check then answers "up to date" and the stale
     * body is never rebuilt. tocNeedsRebuild compares the actual TOC link
     * set against the current listing, so it flags exactly that case.
     */
    @Test
    fun `tocNeedsRebuild flags a stale directory body even when hashes match`() = runTest {
        val src = guide()
        ImportSources.import(src, ctx, zh = true)
        val toc = dao.getActiveNotesWithHiddenOnce().first {
            runCatching { E2eeManager.decryptText(it.title) }.getOrNull() == ImportSources.GUIDE_TOC_TITLE
        }

        assertFalse("fresh TOC matches the bundled listing", ImportSources.tocNeedsRebuild(ctx, src.id))

        // 旧安装：目录正文只挂到前 34 章，第 35 章链接缺失。
        val stale = buildString {
            append("高性价比人生指南 · 完整版（34 章）\n\n")
            repeat(34) { i ->
                val num = String.format("%02d", i + 1)
                append("[[📚 高性价比人生指南·$num 旧标题]]")
                if (i < 33) append("\n\n")
            }
        }
        dao.updateNote(toc.copy(content = E2eeManager.encryptText(stale)))

        assertTrue("stale TOC body must be flagged", ImportSources.tocNeedsRebuild(ctx, src.id))
    }
}
