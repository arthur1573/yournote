package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Rule for the tags column on save: it is carried in from the editor, and a
 * `#` typed in the body never overwrites or adds to it.
 */
class TagSaveRuleTest {

    private fun note(content: String, tags: String = "") =
        Note(title = "t", content = content, timestamp = 0, tags = tags)

    @Test
    fun `body hash does not become a tag on read-back`() {
        val saved = note("记录一下 #今日 的实验\nC# 版本 #2", tags = "实验")
        assertEquals(listOf("实验"), noteTags(saved))
    }

    @Test
    fun `note without tags has an empty tag list`() {
        assertEquals(emptyList<String>(), noteTags(note("#1 结论\n#a #b")))
    }
}
