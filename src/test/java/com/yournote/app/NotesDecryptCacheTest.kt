package com.yournote.app

import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The note list memoises decrypted plaintext keyed by (id, updatedAt), because
 * Room re-emits the whole table after any write and re-running AES-GCM over
 * every note was what made the app crawl once the notebook grew. The risk of
 * that cache is returning stale text for a note that just changed — this pins
 * that behaviour down.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotesDecryptCacheTest : PersistenceHarness() {

    @Test
    fun `editing a note replaces the cached plaintext`() {
        val title = unique("cache")
        val id = seedNote(title, "first body")
        assertTrue(await { vm.notes.value.any { it.id == id && it.content == "first body" } })

        onDatabase {
            val current = dao.getNoteById(id)!!
            dao.updateNote(
                current.copy(content = "second body", updatedAt = current.updatedAt + 5_000)
            )
        }

        assertTrue(
            await {
                vm.notes.value.firstOrNull { it.id == id }?.content == "second body"
            }
        )
    }

    @Test
    fun `deleting a note removes it from the cached list`() {
        val title = unique("cache-del")
        val id = seedNote(title, "body")
        assertTrue(await { vm.notes.value.any { it.id == id } })

        onDatabase { dao.deleteNote(dao.getNoteById(id)!!) }

        assertTrue(await { vm.notes.value.none { it.id == id } })
    }
}
