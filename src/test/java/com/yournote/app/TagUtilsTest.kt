package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TagUtilsTest {

    @Test
    fun `extractContentTags parses chinese and english tags in order`() {
        val content = "#工作 今天处理 #工作 的收尾，同时推进 #ios 版本和 #Focus"
        val tags = extractContentTags(content)
        assertEquals(listOf("工作", "ios", "Focus"), tags)
    }

    @Test
    fun `extractContentTags deduplicates and preserves order`() {
        val content = "#a #b #a #c #b"
        assertEquals(listOf("a", "b", "c"), extractContentTags(content))
    }

    @Test
    fun `extractContentTags handles underscores and digits`() {
        val content = "#v0_6 测试 #tag2 内容"
        assertEquals(listOf("v0_6", "tag2"), extractContentTags(content))
    }

    @Test
    fun `extractContentTags returns empty for no tags`() {
        assertTrue(extractContentTags("普通正文没有标签").isEmpty())
        assertTrue(extractContentTags("").isEmpty())
    }

    @Test
    fun `removeTagLines strips pure tag lines`() {
        val content = "#工作 #灵感\n这是正文内容\n#待办"
        assertEquals("这是正文内容", removeTagLines(content).trim())
    }

    @Test
    fun `removeTagLines keeps inline tags inside paragraphs`() {
        val content = "正文提到 #工作 事项\n继续写正文"
        val result = removeTagLines(content)
        assertTrue(result.contains("#工作"))
        assertTrue(result.contains("继续写正文"))
    }

    @Test
    fun `removeTagLines handles empty and tag-only content`() {
        assertEquals("", removeTagLines("").trim())
        assertEquals("", removeTagLines("#a #b").trim())
    }

    @Test
    fun `removeTagLines collapses triple newlines`() {
        val content = "#a\n\n\n正文"
        assertEquals("正文", removeTagLines(content).trim())
    }
}
