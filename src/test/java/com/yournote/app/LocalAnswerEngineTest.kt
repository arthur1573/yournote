package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalAnswerEngineTest {

    private fun note(id: Int, title: String, content: String) = Note(
        id = id,
        uuid = "uuid-$id",
        title = title,
        content = content,
        timestamp = 0L,
        createdAt = 0L,
        updatedAt = 0L
    )

    @Test
    fun `tokenize splits ascii words and ignores operators`() {
        assertEquals(listOf("9", "7"), LocalAnswerEngine.tokenize("9*7"))
        assertEquals(listOf("hello", "world"), LocalAnswerEngine.tokenize("hello world"))
    }

    @Test
    fun `tokenize produces bigrams for chinese`() {
        assertEquals(listOf("标签", "签测", "测试"), LocalAnswerEngine.tokenize("标签测试"))
    }

    @Test
    fun `tokenize returns empty for blank query`() {
        assertTrue(LocalAnswerEngine.tokenize("").isEmpty())
        assertTrue(LocalAnswerEngine.tokenize("   ").isEmpty())
    }

    @Test
    fun `math query with no note hits yields no sources`() {
        val notes = listOf(
            note(1, "购物清单", "牛奶 鸡蛋 面包"),
            note(2, "会议纪要", "讨论了项目排期")
        )
        val answer = LocalAnswerEngine.answer("9*7", notes)
        assertEquals("9*7", answer.query)
        assertTrue("数字题不应有 Sources", answer.notes.isEmpty())
    }

    @Test
    fun `note with two body keyword hits becomes a citation`() {
        val notes = listOf(note(1, "工作", "今天推进标签功能，标签解析已完成，标签测试通过"))
        val answer = LocalAnswerEngine.answer("标签", notes)
        assertTrue("正文命中 >=2 应显示 Sources", answer.notes.isNotEmpty())
        assertEquals(1, answer.notes.size)
        assertEquals("工作", answer.notes[0].title)
    }

    @Test
    fun `single incidental bigram hit is not a citation`() {
        val notes = listOf(note(1, "笔记A", "12月8日开会，无关内容很多"))
        val answer = LocalAnswerEngine.answer("12*8", notes)
        assertTrue("单个偶然命中不应成为引用", answer.notes.isEmpty())
    }

    @Test
    fun `title hit is weighted higher`() {
        val notes = listOf(
            note(1, "标签使用指南", "关于标签的说明"),
            note(2, "其他", "标签 标签")
        )
        val answer = LocalAnswerEngine.answer("标签", notes)
        assertTrue(answer.notes.isNotEmpty())
        // 标题命中(6) 应排在正文两次命中(2)之前
        assertEquals("标签使用指南", answer.notes[0].title)
    }

    @Test
    fun `empty query returns empty answer`() {
        val answer = LocalAnswerEngine.answer("", listOf(note(1, "标题", "内容")))
        assertTrue(answer.notes.isEmpty())
        assertTrue(answer.keywords.isEmpty())
    }

    @Test
    fun `points extract sentences containing keywords`() {
        val notes = listOf(note(1, "测试", "标签系统已完成。标签解析正常。下一步做搜索优化。"))
        val answer = LocalAnswerEngine.answer("标签", notes)
        assertTrue("应提取含关键词的句子", answer.points.any { it.contains("标签系统已完成") })
    }
}
