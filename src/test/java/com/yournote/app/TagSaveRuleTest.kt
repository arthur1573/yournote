package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Test

/** Rules that decide what lands in the note's `tags` column on save. */
class TagSaveRuleTest {

    @Test
    fun `content tags win when the body has a tag line`() {
        assertEquals("工作 灵感", resolveTagsForSave("工作 灵感", "旧标签"))
    }

    @Test
    fun `missing content tags keep the stored value`() {
        // This is the re-open case: the editor posts the cleaned body, which has
        // no `#tag` line, and the column must not be wiped.
        assertEquals("工作 灵感", resolveTagsForSave("", "工作 灵感"))
    }

    @Test
    fun `first save of a note starts from the body`() {
        assertEquals("", resolveTagsForSave("", null))
        assertEquals("工作", resolveTagsForSave("工作", null))
    }

    @Test
    fun `tag line is readable through the editor round trip`() {
        val content = "正文第一行\n\n#工作 #灵感"
        assertEquals(listOf("工作", "灵感"), extractContentTags(content))
        // What the editor stores after a save: tags column filled, body cleaned.
        assertEquals("工作 灵感", tagsColumnFrom(content))
        assertEquals("正文第一行", removeTagLines(content).trimEnd())
    }
}
