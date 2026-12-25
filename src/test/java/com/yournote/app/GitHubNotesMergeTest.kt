package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The content-fingerprint second pass in [GitHubNotes.merge]: notes imported
 * before the stable-UUID change carry random uuids, so the same guide chapter
 * or RSS article can exist under two uuids in the mirror. Same title + same
 * normalized body folds them together; a same-titled note with a genuinely
 * different body must be left alone.
 */
class GitHubNotesMergeTest {

    private fun note(uuid: String, title: String, body: String, updatedAt: Long = 0L, id: Int = 0, deletedAt: Long? = null) =
        Note(
            id = id,
            uuid = uuid,
            title = title,
            content = body,
            timestamp = updatedAt,
            createdAt = updatedAt,
            updatedAt = updatedAt,
            deletedAt = deletedAt
        )

    @Test
    fun `same article different uuid folds to one`() {
        val remote = listOf(
            note("a5ea8bfe-0000-0000-0000-000000000001", "套娃", "正文内容", 1000),
            note("ceb2472c-0000-0000-0000-000000000002", "套娃", "正文内容", 2000)
        )
        val merged = GitHubNotes.merge(emptyList(), remote)
        assertEquals(1, merged.upload.size)
        assertEquals(1, merged.drop.size)
        // The newer, longer copy survives.
        assertEquals(2000, merged.upload.first().updatedAt)
    }

    @Test
    fun `image local filename difference still matches`() {
        val remote = listOf(
            note("u-1", "周刊", "导语\n[img:img_1111_a.jpg]\n结语", 1000),
            note("u-2", "周刊", "导语\n[img:img_2222_b.jpg]\n结语", 2000)
        )
        val merged = GitHubNotes.merge(emptyList(), remote)
        assertEquals(1, merged.upload.size)
        assertEquals(1, merged.drop.size)
    }

    @Test
    fun `same title different body stays separate`() {
        val remote = listOf(
            note("u-1", "胡萝卜文集3", "第一条短内容", 1000),
            note("u-2", "胡萝卜文集3", "另一段完全不同的较长正文内容", 2000)
        )
        val merged = GitHubNotes.merge(emptyList(), remote)
        assertEquals(2, merged.upload.size)
        assertTrue(merged.drop.isEmpty())
    }

    @Test
    fun `short guide shell contained in longer article is dropped`() {
        val long = "完整章节正文" + "细节".repeat(20)
        val remote = listOf(
            note("u-old", "Guide 15", long, 2000),
            note("u-new", "Guide 15", "完整章节正文", 1000)
        )
        val merged = GitHubNotes.merge(emptyList(), remote)
        assertEquals(1, merged.upload.size)
        assertEquals(1, merged.drop.size)
        assertEquals(long, merged.upload.first().content)
    }

    @Test
    fun `restored local-only shell is kept when remote has no backup`() {
        val long = "完整章节正文" + "细节".repeat(20)
        val local = listOf(
            note("u-old", "Guide 15", "完整章节正文", 1000, id = 1),
            note("u-new", "Guide 15", long, 2000, id = 2)
        )
        val merged = GitHubNotes.merge(local, emptyList())
        assertEquals(2, merged.upload.size)
        assertTrue("local-only restored shell must not be dropped", merged.drop.isEmpty())
    }

    @Test
    fun `local shell still folds when remote holds the full copy`() {
        val long = "完整章节正文" + "细节".repeat(20)
        val local = listOf(note("u-old", "Guide 15", "完整章节正文", 1000, id = 1))
        val remote = listOf(note("u-new", "Guide 15", long, 2000))
        val merged = GitHubNotes.merge(local, remote)
        assertEquals(1, merged.upload.size)
        assertEquals(1, merged.drop.size)
    }

    @Test
    fun `two-device conflict keeps winner and retaining losing copy`() {
        val local = note("u-1", "周报", "本地写的第一段内容", 1000, id = 1)
        val remote = note("u-1", "周报", "远端改的另一段内容", 2000)
        val merged = GitHubNotes.merge(listOf(local), listOf(remote))

        assertEquals(1, merged.toLocal.size)
        val winner = merged.toLocal.first()
        assertTrue(winner.conflict)
        assertEquals("", winner.conflictOf)
        assertEquals(2000, winner.updatedAt)

        assertEquals(1, merged.conflicts.size)
        val copy = merged.conflicts.first()
        assertTrue(copy.conflict)
        assertEquals("u-1", copy.conflictOf)
        assertTrue(copy.uuid != "u-1")
        assertTrue(copy.title.endsWith("（冲突副本）"))
        assertEquals("本地写的第一段内容", copy.content)
    }

    @Test
    fun `identical copies do not raise a conflict`() {
        val local = note("u-1", "周报", "相同正文", 1000, id = 1)
        val remote = note("u-1", "周报", "相同正文", 2000)
        val merged = GitHubNotes.merge(listOf(local), listOf(remote))
        assertTrue(merged.conflicts.isEmpty())
    }

    @Test
    fun `subset body is not a conflict and keeps the longer local copy`() {
        val local = note("u-1", "胡萝卜文集3", "段落一正文。段落二正文。段落三正文。", 1000, id = 1)
        val remote = note("u-1", "胡萝卜文集3", "段落一正文。", 2000)
        val merged = GitHubNotes.merge(listOf(local), listOf(remote))
        assertTrue(merged.conflicts.isEmpty())
        val kept = merged.upload.first { it.uuid == "u-1" }
        assertTrue(kept.content.contains("段落三正文"))
    }

    @Test
    fun `subset body is not a conflict and keeps the longer remote copy`() {
        val local = note("u-1", "周刊", "导语一句。", 1000, id = 1)
        val remote = note("u-1", "周刊", "导语一句。正文第二段。", 2000)
        val merged = GitHubNotes.merge(listOf(local), listOf(remote))
        assertTrue(merged.conflicts.isEmpty())
        assertTrue(merged.toLocal.first().content.contains("正文第二段"))
    }

    @Test
    fun `local empty shell overwritten by remote does not raise a conflict`() {
        val local = note("u-1", "周报", "", 1000, id = 1)
        val remote = note("u-1", "周报", "远端正文", 2000)
        val merged = GitHubNotes.merge(listOf(local), listOf(remote))
        assertTrue(merged.conflicts.isEmpty())
    }

    @Test
    fun `same-source refresh on both sides follows LWW without a conflict copy`() {
        val local = note("u-1", "周刊", "Source: wyl\n\n旧稿导语", 1000, id = 1)
        val remote = note("u-1", "周刊", "Source: wyl\n\n新稿更长的导语", 2000)
        val merged = GitHubNotes.merge(listOf(local), listOf(remote))
        assertTrue("same-source refresh must not retain a losing copy", merged.conflicts.isEmpty())
        assertEquals(2000, merged.toLocal.first().updatedAt)
    }

    @Test
    fun `hand-edited side still conflicts with a fresh import`() {
        val local = note("u-1", "周刊", "用户自己改的一段正文", 1000, id = 1)
        val remote = note("u-1", "周刊", "Source: wyl\n\n新稿导语", 2000)
        val merged = GitHubNotes.merge(listOf(local), listOf(remote))
        assertEquals(1, merged.conflicts.size)
        assertTrue(merged.toLocal.first().conflict)
    }

    @Test
    fun `remote tombstone buries the still-active local copy`() {
        val local = note("u-1", "周报", "本地正文", 1000, id = 1)
        val remote = note("u-1", "周报", "", 2000, deletedAt = 2000)
        val merged = GitHubNotes.merge(listOf(local), listOf(remote))

        assertEquals(1, merged.toLocal.size)
        val marked = merged.toLocal.first()
        assertEquals(2000L, marked.deletedAt)
        assertFalse(marked.conflict)
        // Local body survives the marker; only the deletion flag is applied.
        assertEquals("本地正文", marked.content)
    }

    @Test
    fun `local edit after the drop revives over the remote tombstone`() {
        val local = note("u-1", "周报", "删掉之后又改过的正文", 3000, id = 1)
        val remote = note("u-1", "周报", "", 2000, deletedAt = 2000)
        val merged = GitHubNotes.merge(listOf(local), listOf(remote))

        val kept = merged.toLocal.first()
        assertEquals(null, kept.deletedAt)
        assertEquals("删掉之后又改过的正文", kept.content)
    }

    @Test
    fun `both tombstones keep the newer deletion marker`() {
        val local = note("u-1", "周报", "", 1000, id = 1, deletedAt = 1000)
        val remote = note("u-1", "周报", "", 2000, deletedAt = 2000)
        val merged = GitHubNotes.merge(listOf(local), listOf(remote))

        assertEquals(2000L, merged.toLocal.first().deletedAt)
    }

    @Test
    fun `remote tombstone alone does not materialize a local row`() {
        val remote = note("u-1", "周报", "", 2000, deletedAt = 2000)
        val merged = GitHubNotes.merge(emptyList(), listOf(remote))
        assertTrue(merged.toLocal.isEmpty())
    }

    @Test
    fun `tombstone paths match by uuid stem ignoring slug drift`() {
        val tomb = note("a5ea8bfe-0000-0000-0000-000000000001", "新标题", "", deletedAt = 2000)
        val active = note("ceb2472c-0000-0000-0000-000000000002", "周报", "正文", 1000)
        val files = mapOf(
            "notes/旧标题-a5ea8bfe.md" to "sha1",
            "notes/周报-ceb2472c.md" to "sha2"
        )
        val paths = GitHubNotes.tombstonePaths(files, listOf(tomb, active))
        assertEquals(setOf("notes/旧标题-a5ea8bfe.md"), paths)
    }

    @Test
    fun `tombstone paths are empty when no note is deleted`() {
        val active = note("ceb2472c-0000-0000-0000-000000000002", "周报", "正文", 1000)
        val files = mapOf("notes/周报-ceb2472c.md" to "sha2")
        assertTrue(GitHubNotes.tombstonePaths(files, listOf(active)).isEmpty())
    }

    @Test
    fun `tombstone without a matching remote file is dropped`() {
        val tomb = note("a5ea8bfe-0000-0000-0000-000000000001", "新标题", "", deletedAt = 2000)
        val files = mapOf("notes/周报-ceb2472c.md" to "sha2")
        assertTrue(GitHubNotes.tombstonePaths(files, listOf(tomb)).isEmpty())
    }
}
