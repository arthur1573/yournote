package com.yournote.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first

/**
 * Functional tests for the note data layer (Room on a real in-memory SQLite,
 * running inside Robolectric on the JVM — no emulator or device needed).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NoteDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: NoteDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.noteDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun note(title: String, content: String = "", pinned: Boolean = false) =
        Note(title = title, content = content, pinned = pinned, tags = "")

    @Test
    fun `insert and read back a note`() = runBlocking {
        val id = dao.insertNote(note("测试笔记", "内容A"))
        val got = dao.getNoteById(id.toInt())
        assertNotNull(got)
        assertEquals("测试笔记", got!!.title)
        assertEquals("内容A", got.content)
    }

    @Test
    fun `soft delete hides note but keeps it restorable`() = runBlocking {
        val id = dao.insertNote(note("待删", "x"))
        dao.softDeleteNote(id.toInt(), 1000L)
        assertTrue(dao.getActiveNotesOnce().none { it.id == id.toInt() })
        assertTrue(dao.getTrashNotes().first().any { it.id == id.toInt() })
        dao.restoreNote(id.toInt())
        assertTrue(dao.getActiveNotesOnce().any { it.id == id.toInt() })
    }

    @Test
    fun `pinned notes sort before others in widget feed`() = runBlocking {
        dao.insertNote(note("普通", "a"))
        val pinnedId = dao.insertNote(note("置顶", "b", pinned = true))
        val feed = dao.getRecentNotesForWidget()
        assertEquals(pinnedId.toInt(), feed.first().id)
        assertTrue(feed.first().pinned)
    }

    @Test
    fun `pinning and unpinning via dao`() = runBlocking {
        val id = dao.insertNote(note("n", "x"))
        dao.setPinned(id.toInt(), true)
        assertTrue(dao.getNoteById(id.toInt())!!.pinned)
        dao.setPinned(id.toInt(), false)
        assertFalse(dao.getNoteById(id.toInt())!!.pinned)
    }

    @Test
    fun `empty trash permanently deletes`() = runBlocking {
        val id = dao.insertNote(note("垃圾", "x"))
        dao.softDeleteNote(id.toInt(), 1L)
        dao.emptyTrash()
        assertNull(dao.getNoteById(id.toInt()))
        assertTrue(dao.getAllNotesRaw().none { it.id == id.toInt() })
    }

    @Test
    fun `title lookup is case and trim insensitive`() = runBlocking {
        dao.insertNote(note("  Hello World  ", "x"))
        val got = dao.getActiveNoteByTitleCI("hello world")
        assertNotNull(got)
        assertEquals("  Hello World  ", got!!.title)
    }

    @Test
    fun `version history snapshots and trim keeps latest`() = runBlocking {
        val id = dao.insertNote(note("版本", "v1")).toInt()
        dao.insertVersion(NoteVersion(noteId = id, title = "版本", content = "v1", createdAt = 100L))
        dao.insertVersion(NoteVersion(noteId = id, title = "版本", content = "v2", createdAt = 200L))
        dao.insertVersion(NoteVersion(noteId = id, title = "版本", content = "v3", createdAt = 300L))

        val versions = dao.getVersions(id)
        assertEquals(3, versions.size)
        // newest first
        assertEquals("v3", versions.first().content)

        dao.trimVersions(id, keep = 2)
        val trimmed = dao.getVersions(id)
        assertEquals(2, trimmed.size)
        assertEquals("v3", trimmed[0].content)
        assertEquals("v2", trimmed[1].content)
    }

    @Test
    fun `deleting a note removes its versions`() = runBlocking {
        val id = dao.insertNote(note("清理", "x")).toInt()
        dao.insertVersion(NoteVersion(noteId = id, title = "清理", content = "x"))
        dao.deleteVersionsForNote(id)
        assertEquals(0, dao.countVersions(id))
    }

    @Test
    fun `reminder can be set and cleared`() = runBlocking {
        val id = dao.insertNote(note("提醒", "x")).toInt()
        dao.setReminder(id, 123456789L)
        assertEquals(123456789L, dao.getNoteById(id)!!.reminderAt)
        dao.setReminder(id, null)
        assertNull(dao.getNoteById(id)!!.reminderAt)
    }
}
