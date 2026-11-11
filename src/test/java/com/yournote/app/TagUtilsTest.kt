package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `#` in the note body is ordinary text. Only the dedicated tags column holds
 * tags, which is why typing "C#" or "#1 结论" can no longer mint one.
 */
class TagUtilsTest {

    private fun note(content: String, tags: String = "") =
        Note(title = "t", content = content, timestamp = 0, tags = tags)

    @Test
    fun `hash inside prose is not a tag`() {
        val body = "今天用 C# 写了个 demo，#1 问题是编译慢，#工作 只是正文里的符号"
        assertTrue(noteTags(note(body)).isEmpty())
    }

    @Test
    fun `tag-only lines in the body are still not tags`() {
        assertTrue(noteTags(note("正文\n\n#工作 #灵感")).isEmpty())
    }

    @Test
    fun `tags come from the column`() {
        assertEquals(listOf("工作", "灵感"), noteTags(note("随便写点 #工作", "工作 灵感")))
    }

    @Test
    fun `column is split on spaces and trimmed`() {
        assertEquals(listOf("a", "b"), noteTags(note("", " a  b ")))
        assertTrue(noteTags(note("", "")).isEmpty())
    }
}
