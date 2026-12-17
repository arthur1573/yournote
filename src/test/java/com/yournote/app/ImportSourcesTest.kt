package com.yournote.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import java.util.UUID

/**
 * Unit tests for the optional import library (ImportSources).
 *
 * Runs on the JVM under Robolectric — no emulator or device needed.
 * Covers:
 *  - Source localization / type labels (pure logic)
 *  - load() parsing of the bundled assets/import_sources.json
 *  - fetchContent() for builtin assets and its null/error paths
 *
 * Network-backed sources (github_readme, markdown_url) are NOT exercised
 * here — unit tests must not depend on the network. Their parsing is
 * covered indirectly via load().
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ImportSourcesTest {

    private fun fakeSource(
        type: String = "builtin",
        file: String? = "guide.txt",
        url: String? = null
    ) = ImportSources.Source(
        id = "test",
        title = "中文标题",
        titleEn = "English Title",
        desc = "中文描述",
        descEn = "English Desc",
        type = type,
        file = file,
        url = url
    )

    // ── Source pure logic ──────────────────────────────────────────

    @Test
    fun `localizedTitle picks zh or en`() {
        val s = fakeSource()
        assertEquals("中文标题", s.localizedTitle(zh = true))
        assertEquals("English Title", s.localizedTitle(zh = false))
    }

    @Test
    fun `localizedDesc picks zh or en`() {
        val s = fakeSource()
        assertEquals("中文描述", s.localizedDesc(zh = true))
        assertEquals("English Desc", s.localizedDesc(zh = false))
    }

    @Test
    fun `typeLabel maps known types and passes unknown through`() {
        assertEquals("内置", fakeSource(type = "builtin").typeLabel(zh = true))
        assertEquals("GitHub", fakeSource(type = "github_readme").typeLabel(zh = true))
        assertEquals("URL", fakeSource(type = "markdown_url").typeLabel(zh = true))
        assertEquals("weird", fakeSource(type = "weird").typeLabel(zh = true))
    }

    // ── load() parses the bundled JSON ────────────────────────────

    @Test
    fun `load returns the curated sources`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val sources = ImportSources.load(ctx)
        // One curated life guide plus the bundled README / usage guide.
        assertEquals(2, sources.size)
        val ids = sources.map { it.id }.toSet()
        assertTrue(ids.contains("guide-full"))
        assertTrue(ids.contains("app-readme"))
        // Dropped entries must not come back.
        assertFalse(ids.contains("yournote-readme"))
        assertFalse(ids.contains("awesome-list"))
    }

    @Test
    fun `library keeps only the life guide and the bundled readme`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val sources = ImportSources.load(ctx)
        // The repo's own old README source was dropped; only the bundled
        // app README / usage guide remains as a builtin entry.
        assertTrue(sources.none { it.type == "github_readme" })
        assertTrue(sources.none { it.id == "yournote-readme" })
        val builtin = sources.filter { it.type == "builtin" }
        assertEquals(listOf("app-readme"), builtin.map { it.id })
        val guide = sources.first()
        assertEquals("github_multi", guide.type)
        assertEquals("guide_full.json", guide.chapters)
    }

    // ── fetchContent() ─────────────────────────────────────────────

    @Test
    fun `fetchContent builtin reads bundled asset text`() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val content = ImportSources.fetchContent(fakeSource(), ctx)
        assertTrue(content != null && content.length > 100)
    }

    @Test
    fun `fetchContent returns null when builtin has no file`() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertNull(ImportSources.fetchContent(fakeSource(file = null), ctx))
    }

    @Test
    fun `fetchContent returns null when markdown url is missing`() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val s = ImportSources.Source(
            id = "x", title = "t", titleEn = "t",
            desc = "d", descEn = "d",
            type = "markdown_url", url = null
        )
        assertNull(ImportSources.fetchContent(s, ctx))
    }

    @Test
    fun `fetchContent returns null for unknown type`() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val s = ImportSources.Source(
            id = "x", title = "t", titleEn = "t",
            desc = "d", descEn = "d",
            type = "does_not_exist"
        )
        assertNull(ImportSources.fetchContent(s, ctx))
    }
    /**
     * "默认导入人生指南": the guide is the app's own content, so a fresh install
     * must end up with it without the user tapping 导入. An older build wrote
     * `guide_user_removed` when the guide was deleted and then skipped the
     * bootstrap forever — the guide "never came back".
     */
    @Test
    fun `guide import is on by default`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("yournote_imports", Context.MODE_PRIVATE).edit().clear().commit()

        assertTrue(ImportSources.isAutoImportEnabled(ctx))
    }

    @Test
    fun `a legacy user-removed flag no longer blocks the bootstrap`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("yournote_imports", Context.MODE_PRIVATE).edit().clear().commit()
        ctx.getSharedPreferences("yournote_imports", Context.MODE_PRIVATE).edit()
            .putBoolean("guide_user_removed", true)
            .commit()

        assertTrue("deleting the guide is not a permanent opt-out", ImportSources.isAutoImportEnabled(ctx))
        assertFalse(
            "the retired flag must not survive the migration",
            ctx.getSharedPreferences("yournote_imports", Context.MODE_PRIVATE)
                .contains("guide_user_removed")
        )
    }

    @Test
    fun `turning the switch off survives a relaunch`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("yournote_imports", Context.MODE_PRIVATE).edit().clear().commit()

        ImportSources.setAutoImportEnabled(ctx, false)
        assertFalse(ImportSources.isAutoImportEnabled(ctx))

        ImportSources.setAutoImportEnabled(ctx, true)
        assertTrue(ImportSources.isAutoImportEnabled(ctx))
    }

}

// ── Custom import: arbitrary user input ───────────────────────────

class ParseUserInputTest {
    @Test
    fun `github repo link maps to raw README`() {
        val p = ImportSources.parseUserInput("https://github.com/foo/bar")!!
        assertEquals("https://raw.githubusercontent.com/foo/bar/HEAD/README.md", p.url)
        assertEquals("bar (GitHub)", p.defaultTitle)
    }

    @Test
    fun `github link without scheme works`() {
        val p = ImportSources.parseUserInput("github.com/foo/bar")!!
        assertEquals("https://raw.githubusercontent.com/foo/bar/HEAD/README.md", p.url)
    }

    @Test
    fun `github link with extra path segments still maps to repo README`() {
        val p = ImportSources.parseUserInput("https://github.com/foo/bar/blob/main/README.md")!!
        assertEquals("https://raw.githubusercontent.com/foo/bar/HEAD/README.md", p.url)
    }

    @Test
    fun `raw github link is used as-is`() {
        val p = ImportSources.parseUserInput("https://raw.githubusercontent.com/foo/bar/main/README.md")!!
        assertEquals("https://raw.githubusercontent.com/foo/bar/main/README.md", p.url)
    }

    @Test
    fun `arbitrary article url passes through with host title`() {
        val p = ImportSources.parseUserInput("https://example.com/blog/post.md")!!
        assertEquals("https://example.com/blog/post.md", p.url)
        assertEquals("example.com", p.defaultTitle)
    }

    @Test
    fun `invalid input returns null`() {
        assertNull(ImportSources.parseUserInput(""))
        assertNull(ImportSources.parseUserInput("not a url"))
        assertNull(ImportSources.parseUserInput("ftp://example.com/x"))
        assertNull(ImportSources.parseUserInput("https://github.com/onlyowner"))
    }
}

// ── Source reference ─────────────────────────────────────────────

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SourceRefTest {
    @Test
    fun `sourceUrl parsed from json for each source`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val byId = ImportSources.load(ctx).associateBy { it.id }
        assertEquals("https://github.com/eternity4719/HowToLiveBetter", byId["guide-full"]!!.sourceUrl)
        // Curated guide plus the bundled app README entry.
        assertEquals(setOf("guide-full", "app-readme"), byId.keys)
    }

    @Test
    fun `withSourceRef appends footer when url present`() {
        val out = ImportSources.withSourceRef("hello", "https://github.com/x/y")
        assertTrue(out.endsWith("来源（Source）：https://github.com/x/y"))
        assertTrue(out.contains("\n\n---\n"))
    }

    @Test
    fun `withSourceRef keeps content unchanged without url`() {
        assertEquals("hello", ImportSources.withSourceRef("hello", null))
        assertEquals("hello", ImportSources.withSourceRef("hello", "  "))
    }
}

// ── Multi-chapter (full guide) ────────────────────────────────────

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GuideFullTest {
    private fun guideFullSource() = ImportSources.load(
        ApplicationProvider.getApplicationContext<Context>()
    ).first { it.type == "github_multi" }

    /** Chapters in the bundled Chinese guide list, tracked dynamically. */
    private fun chapterCount(): Int {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val text = ctx.assets.open("guide_full.json").bufferedReader().use { it.readText() }
        return JSONObject(text).getJSONArray("chapters").length()
    }

    @Test
    fun `chapter list contains all bundled chapters`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val chapters = ImportSources.loadChapters(ctx, guideFullSource())!!
        assertEquals(chapterCount(), chapters.size)
        assertEquals("01", chapters.first().num)
        assertTrue(chapters.first().title.contains("早死"))
        // The chapters ship inside the APK again (content/ merged into assets):
        // a fresh install must have the guide without any network.
        assertTrue(chapters.all { it.url.startsWith("asset://book/") })
        assertNotNull(ctx.assets.list("book")?.firstOrNull())
    }

    @Test
    fun `every bundled chapter is readable from the apk`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val chapters = ImportSources.loadChapters(ctx, guideFullSource())!!
        assertEquals(chapterCount(), chapters.size)
        val empty = chapters.filter { ch ->
            ctx.assets.open(ch.url.removePrefix("asset://")).use { it.readBytes().size < 100 }
        }
        assertTrue("empty chapters: ${empty.map { it.num }}", empty.isEmpty())
    }

    @Test
    fun `chapter note title embeds num and title`() {
        val ch = ImportSources.Chapter("05", "05-不要浪费钱.md", "不要浪费钱", "https://x/05.md")
        assertEquals("📚 高性价比人生指南·05 不要浪费钱", ImportSources.chapterNoteTitle(ch))
    }

    @Test
    fun `toc body has a backlink per chapter`() {
        val chs = listOf(
            ImportSources.Chapter("01", "01.md", "不要早死", "u1"),
            ImportSources.Chapter("02", "02.md", "不要慢慢死", "u2")
        )
        val body = ImportSources.buildTocBody(chs, "https://github.com/x/y")
        assertTrue(body.contains("[[📚 高性价比人生指南·01 不要早死]]"))
        assertTrue(body.contains("[[📚 高性价比人生指南·02 不要慢慢死]]"))
        assertTrue(body.endsWith("https://github.com/x/y"))
    }

    @Test
    fun `chapter body has back-to-toc header and source footer`() {
        val ch = ImportSources.Chapter("01", "01.md", "不要早死", "u1")
        val body = ImportSources.buildChapterBody(ch, "正文内容", "https://github.com/x/y")
        assertTrue(body.startsWith("[[📚 高性价比人生指南（完整版·目录）]] · 返回目录"))
        assertTrue(body.contains("正文内容"))
        assertTrue(body.endsWith("https://github.com/x/y"))
    }
}

// ── Import records & cascade delete ───────────────────────────────

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ImportRecordsTest {
    @Test
    fun `record then list returns the import`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ImportSources.recordImport(ctx, "guide-full", "目录", "📚 高性价比人生指南")
        ImportSources.recordImport(ctx, "custom-article", "文章", "一篇导入的文章")
        val records = ImportSources.getImportRecords(ctx)
        assertEquals(2, records.size)
        val gf = records.first { it.sourceId == "guide-full" }
        assertEquals("📚 高性价比人生指南", gf.titlePrefix)
        runBlocking { ImportSources.deleteImport(ctx, records[0]) }
        assertEquals(1, ImportSources.getImportRecords(ctx).size)
    }

    @Test
    fun `deleteImport removes only matching notes`() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dao = AppDatabase.getDatabase(ctx).noteDao()
        val now = System.currentTimeMillis()
        fun mk(title: String) = Note(
            title = title, content = "c", timestamp = now,
            createdAt = now, updatedAt = now, uuid = UUID.randomUUID().toString()
        )
        dao.insertNote(mk("📚 高性价比人生指南（完整版·目录）"))
        dao.insertNote(mk("📚 高性价比人生指南·01 不要早死"))
        dao.insertNote(mk("高性价比人生指南（精选）"))
        dao.insertNote(mk("我的私人笔记"))

        ImportSources.recordImport(ctx, "guide-full", "目录", "📚 高性价比人生指南")
        val rec = ImportSources.getImportRecords(ctx).first { it.sourceId == "guide-full" }
        val deleted = ImportSources.deleteImport(ctx, rec)
        assertEquals(2, deleted)
        val titles = dao.getActiveNotesOnce().map { it.title }
        assertTrue(titles.contains("高性价比人生指南（精选）"))
        assertTrue(titles.contains("我的私人笔记"))
        assertFalse(titles.any { it.startsWith("📚 高性价比人生指南") })
        assertTrue(ImportSources.getImportRecords(ctx).none { it.sourceId == "guide-full" })
    }

}
