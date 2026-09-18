package com.yournote.app

import org.junit.Assert.assertTrue
import org.junit.Test

class NoteTemplatesTest {

    private val regex = Regex("""\d{4}-\d{2}-\d{2}""")
    private val timeRegex = Regex("""\d{2}:\d{2}""")

    @Test
    fun `resolve replaces date placeholder`() {
        val result = NoteTemplates.resolve("日期：{{date}}")
        assertTrue("期望 yyyy-MM-dd 格式，实际: $result", regex.containsMatchIn(result))
    }

    @Test
    fun `resolve replaces time placeholder`() {
        val result = NoteTemplates.resolve("时间：{{time}}")
        assertTrue("期望 HH:mm 格式，实际: $result", timeRegex.containsMatchIn(result))
    }

    @Test
    fun `resolve replaces datetime placeholder`() {
        val result = NoteTemplates.resolve("完整：{{datetime}}")
        assertTrue("期望 yyyy-MM-dd HH:mm 格式，实际: $result", regex.containsMatchIn(result) && timeRegex.containsMatchIn(result))
    }

    @Test
    fun `resolve leaves plain text unchanged`() {
        val text = "这是一段普通文本，没有模板变量"
        assertEquals2(text, NoteTemplates.resolve(text))
    }

    private fun assertEquals2(expected: String, actual: String) {
        if (expected != actual) throw AssertionError("期望 [$expected] 实际 [$actual]")
    }
}
