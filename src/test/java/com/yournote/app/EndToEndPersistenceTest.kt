package com.yournote.app

import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * End-to-end persistence coverage for the features that own data: every case
 * goes through the real ViewModel entry point (or the DAO where the UI talks to
 * it directly) and asserts the state that survives in the database.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EndToEndPersistenceTest : PersistenceHarness() {

    // ─── Notes: create / update ────────────────────────────────────────

    @Test
    fun `new note is persisted with title body and indents`() {
        val title = unique("E2E新建")
        vm.setCurrentNoteId(0)
        vm.autoSaveNote(title, "第一段\n\n第二段", "0;2")
        assertTrue("note never reached the list", await { vm.notes.value.any { it.title == title } })

        val saved = onDatabase { dao.getActiveNoteByTitle(title) }
        assertNotNull(saved)
        // The editor always keeps one trailing newline (removeTagLines adds it).
        assertEquals("第一段\n\n第二段", saved!!.content.trimEnd())
        assertTrue("body must keep its trailing newline", saved.content.endsWith("\n"))
        assertEquals("0;2", saved.indents)
    }

    @Test
    fun `editing an existing note updates it instead of duplicating`() {
        val title = unique("E2E更新")
        vm.setCurrentNoteId(0)
        vm.autoSaveNote(title, "初稿")
        assertTrue(await { vm.notes.value.any { it.title == title } })

        vm.autoSaveNote(title, "改过的正文")
        pump(1500)

        val matches = onDatabase { dao.getActiveNotesOnce().filter { it.title == title } }
        assertEquals("保存产生了重复笔记", 1, matches.size)
        assertEquals("改过的正文", matches[0].content.trimEnd())
    }

    @Test
    fun `rapid saves keep only the last body`() {
        val title = unique("E2E防抖")
        vm.setCurrentNoteId(0)
        vm.autoSaveNote(title, "版本1")
        vm.autoSaveNote(title, "版本2")
        vm.autoSaveNote(title, "版本3")
        pump(2500)

        val saved = onDatabase { dao.getActiveNoteByTitle(title) }
        assertEquals("版本3", saved?.content?.trimEnd())
    }

    // ─── Pin / widget ──────────────────────────────────────────────────

    @Test
    fun `pin flag persists and pinned notes sort before others`() {
        val title = unique("E2E置顶")
        val id = seedNote(title, "正文", pinned = false, hidden = false)
        val note = onDatabase { dao.getNoteById(id) }!!
        vm.setPinned(note, true)
        pump(1200)

        val saved = onDatabase { dao.getNoteById(id) }
        assertTrue("pin did not persist", saved!!.pinned)

        // Widget query orders pinned DESC: the pinned note must come first.
        val widget = onDatabase { dao.getRecentNotesForWidget() }
        assertTrue("widget list empty", widget.isNotEmpty())
        assertEquals("pinned note is not on top of the widget list", id, widget[0].id)
    }

    @Test
    fun `unpinning clears the flag`() {
        val title = unique("E2E取消置顶")
        val id = seedNote(title, "正文", pinned = true, hidden = false)
        vm.setPinned(onDatabase { dao.getNoteById(id) }!!, false)
        pump(1200)
        assertFalse(onDatabase { dao.getNoteById(id) }!!.pinned)
    }

    // ─── Trash lifecycle ───────────────────────────────────────────────

    @Test
    fun `deleting moves the note out of the list and into the trash`() {
        val title = unique("E2E删除")
        val id = seedNote(title)
        pump(800)
        vm.deleteNote(onDatabase { dao.getNoteById(id) }!!)
        pump(1200)

        assertFalse(
            "soft-deleted note still in the active list",
            onDatabase { dao.getActiveNotesOnce() }.any { it.id == id }
        )
        val trash = onDatabase { dao.getTrashNotes().first() }
        assertTrue("trash does not contain the note", trash.any { it.id == id })
        assertNotNull("deletedAt must be stamped", onDatabase { dao.getNoteById(id) }!!.deletedAt)
    }

    @Test
    fun `restoring puts the note back in the list`() {
        val title = unique("E2E恢复")
        val id = seedNote(title)
        vm.deleteNote(onDatabase { dao.getNoteById(id) }!!)
        pump(1200)

        vm.restoreNote(onDatabase { dao.getNoteById(id) }!!)
        pump(1200)

        assertTrue(
            "restored note missing from the active list",
            onDatabase { dao.getActiveNotesOnce() }.any { it.id == id }
        )
        assertNull(onDatabase { dao.getNoteById(id) }!!.deletedAt)
    }

    @Test
    fun `deleting forever removes the note and its history`() {
        val title = unique("E2E彻底删除")
        val id = seedNote(title)
        vm.finalizeVersion(id, title, "旧正文", "")
        pump(1500)
        assertTrue("no version was created", onDatabase { dao.countVersions(id) } > 0)

        vm.deleteNote(onDatabase { dao.getNoteById(id) }!!)
        pump(1000)
        vm.deleteForever(onDatabase { dao.getNoteById(id) }!!)
        pump(1500)

        assertNull("note still in database", onDatabase { dao.getNoteById(id) })
        assertEquals("versions survived the delete", 0, onDatabase { dao.countVersions(id) })
    }

    @Test
    fun `empty trash clears every deleted note`() {
        val a = unique("E2E清空A")
        val b = unique("E2E清空B")
        val idA = seedNote(a)
        val idB = seedNote(b)
        vm.deleteNote(onDatabase { dao.getNoteById(idA) }!!)
        vm.deleteNote(onDatabase { dao.getNoteById(idB) }!!)
        pump(1500)

        vm.emptyTrash()
        pump(1500)

        val trash = onDatabase { dao.getTrashNotes().first() }
        assertTrue("trash not empty: ${trash.map { it.title }}", trash.none { it.id == idA || it.id == idB })
    }

    // ─── Reminder ──────────────────────────────────────────────────────

    @Test
    fun `reminder timestamp persists and can be cleared`() {
        val id = seedNote(unique("E2E提醒"))
        val at = System.currentTimeMillis() + 60_000
        vm.setReminder(id, at)
        pump(1000)
        assertEquals(at, onDatabase { dao.getNoteById(id) }!!.reminderAt)

        vm.setReminder(id, null)
        pump(1000)
        assertNull(onDatabase { dao.getNoteById(id) }!!.reminderAt)
    }

    // ─── Version history ───────────────────────────────────────────────

    @Test
    fun `snapshot restores the earlier body`() {
        val title = unique("E2E历史")
        val id = seedNote(title, "当前正文")
        vm.finalizeVersion(id, title, "快照正文", "")
        pump(1500)

        val versions = onDatabase { vm.getVersions(id) }
        assertTrue("no snapshot written", versions.isNotEmpty())
        assertEquals("快照正文", versions[0].content)

        val restored = onDatabase { vm.restoreVersion(versions[0]) }
        assertNotNull(restored)
        assertEquals("快照正文", onDatabase { dao.getNoteById(id) }!!.content)
    }

    // ─── Tags (manual dialog path) ─────────────────────────────────────

    @Test
    fun `sets and clears the tags column`() {
        val id = seedNote(unique("E2E标签"))
        vm.setNoteTags(id, "工作 灵感")
        pump(1200)
        assertEquals("工作 灵感", onDatabase { dao.getNoteById(id) }!!.tags)

        vm.setNoteTags(id, "")
        pump(1200)
        assertEquals("", onDatabase { dao.getNoteById(id) }!!.tags)
    }

    // ─── Templates ─────────────────────────────────────────────────────

    @Test
    fun `template can be added renamed and deleted`() {
        val name = unique("E2E模板")
        onDatabase { vm.addTemplate(name, "模板正文") }
        assertTrue(await { vm.templates.value.any { it.name == name } })

        val t = vm.templates.value.first { it.name == name }
        onDatabase { vm.updateTemplate(t.copy(name = "$name-改")) }
        assertTrue(await { vm.templates.value.any { it.name == "$name-改" } })

        onDatabase { vm.deleteTemplate(vm.templates.value.first { it.name == "$name-改" }.id) }
        assertTrue(await { vm.templates.value.none { it.name.startsWith(name) } })
    }

    // ─── Hidden imported chapters ──────────────────────────────────────

    @Test
    fun `hidden chapter stays out of lists but remains readable`() {
        val title = unique("E2E隐藏章节")
        val id = seedNote(title, "章节正文", hidden = true)
        pump(1000)

        assertFalse(
            "hidden note leaked into the visible list",
            onDatabase { dao.getActiveNotesOnce() }.any { it.id == id }
        )
        assertTrue(
            "[[link]] target unreadable",
            onDatabase { dao.getActiveNotesWithHiddenOnce() }.any { it.id == id }
        )
        assertEquals("章节正文", onDatabase { dao.getNoteById(id) }!!.content)
    }

    // ─── Title lookup ([[link]] navigation) ────────────────────────────

    @Test
    fun `openOrCreateByTitle reuses an existing note`() {
        val title = unique("E2E标题")
        val first = onDatabase { vm.openOrCreateByTitle(title) }
        assertNotNull(first)
        val second = onDatabase { vm.openOrCreateByTitle(title) }
        assertEquals("same title created a second note", first, second)

        val found = onDatabase { vm.findNoteByTitle(title) }
        assertNotNull(found)
        assertEquals(first!!, found!!.id)
    }

    // ─── Backup export / import ────────────────────────────────────────

    @Test
    fun `backup exports decryptable payload and rejects a wrong password`() {
        seedNote(unique("E2E备份"), "备份内容")
        pump(1000)

        val payload = vm.exportNotesToJson("pw-e2e")
        val plain = EncryptionUtils.decrypt(payload, "pw-e2e")
        assertNotNull("exported payload is not decryptable with its password", plain)
        assertTrue("payload is not a JSON array", plain!!.trimStart().startsWith("["))

        assertFalse(
            "wrong password was accepted",
            onDatabase { vm.importNotesFromJson(payload, "wrong") }
        )
    }

    @Test
    fun `importing a backup restores a note that was removed`() {
        val title = unique("E2E导入")
        val id = seedNote(title, "导入正文")
        pump(1000)
        val payload = vm.exportNotesToJson("pw-e2e")

        vm.deleteNote(onDatabase { dao.getNoteById(id) }!!)
        pump(1000)
        vm.deleteForever(onDatabase { dao.getNoteById(id) }!!)
        pump(1200)
        assertNull(onDatabase { dao.getNoteById(id) })

        assertTrue(onDatabase { vm.importNotesFromJson(payload, "pw-e2e") })
        pump(1500)
        val restored = onDatabase { dao.getActiveNotesOnce().firstOrNull { it.title == title } }
        assertNotNull("backup did not restore the note", restored)
        assertEquals("导入正文", restored!!.content)
    }
}
