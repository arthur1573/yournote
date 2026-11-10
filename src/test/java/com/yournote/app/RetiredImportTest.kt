package com.yournote.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.test.runTest
import java.util.UUID

/**
 * The built-in "awesome" library entry was dropped. Users who imported it
 * before the change would otherwise keep a stranded note, so the app purges
 * that one import on start — and must leave every other import alone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RetiredImportTest {

    @Before
    fun resetImportStore() {
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("yournote_imports", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun `purge drops the retired awesome import and keeps the rest`() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dao = AppDatabase.getDatabase(ctx).noteDao()
        val now = System.currentTimeMillis()
        fun mk(title: String) = Note(
            title = title, content = "c", timestamp = now,
            createdAt = now, updatedAt = now, uuid = UUID.randomUUID().toString()
        )
        dao.insertNote(mk("awesome（公开仓库示例）"))
        dao.insertNote(mk("📚 高性价比人生指南（完整版·目录）"))

        ImportSources.recordImport(ctx, "guide-full", "目录", "📚 高性价比人生指南")
        ImportSources.recordImport(ctx, "awesome-list", "清单", "awesome（公开仓库示例）")
        assertEquals(2, ImportSources.getImportRecords(ctx).size)

        val removed = ImportSources.purgeRetiredImports(ctx)

        assertEquals(1, removed)
        val left = ImportSources.getImportRecords(ctx)
        assertEquals(1, left.size)
        assertEquals("guide-full", left.first().sourceId)

        val titles = dao.getActiveNotesOnce().map { it.title }
        assertFalse(titles.any { it.startsWith("awesome") })
        assertTrue(titles.contains("📚 高性价比人生指南（完整版·目录）"))
    }

    @Test
    fun `purge is a no-op once the retired record is gone`() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(0, ImportSources.purgeRetiredImports(ctx))
    }
}
