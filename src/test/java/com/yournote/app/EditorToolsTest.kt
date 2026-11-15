package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The note-page menu switches are the only thing keeping optional actions out
 * of the editor's ⋮ menu, so the id table has to stay exactly nine entries with
 * no duplicate keys — one per feature the user asked to be able to hide.
 */
class EditorToolsTest {

    @Test
    fun `every optional action has exactly one switch`() {
        assertEquals(9, EditorTools.ALL.size)
    }

    @Test
    fun `switch ids are unique`() {
        assertEquals(EditorTools.ALL.size, EditorTools.ALL.toSet().size)
    }

    @Test
    fun `the list covers every declared constant`() {
        val constants = listOf(
            EditorTools.PDF, EditorTools.HISTORY, EditorTools.RELATED,
            EditorTools.OUTLINE, EditorTools.TAGS, EditorTools.READ_ALOUD,
            EditorTools.BACKLINKS, EditorTools.PALETTE, EditorTools.EXPORT
        )
        assertEquals(constants.toSet(), EditorTools.ALL.toSet())
    }

    @Test
    fun `ids are stable because they are persisted as preference keys`() {
        // Renaming one of these silently resets the user's choice, so the
        // strings are pinned here on purpose.
        assertEquals(
            listOf("pdf", "history", "related", "outline", "tags", "read_aloud", "backlinks", "palette", "export"),
            EditorTools.ALL
        )
    }
}
