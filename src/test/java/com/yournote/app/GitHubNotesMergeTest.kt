package com.yournote.app

import org.junit.Assert.assertEquals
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

    private fun note(uuid: String, title: String, body: String, updatedAt: Long = 0L, id: Int = 0) =
        Note(
            id = id,
            uuid = uuid,
            title = title,
            content = body,
            timestamp = updatedAt,
            createdAt = updatedAt,
            updatedAt = updatedAt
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
}
