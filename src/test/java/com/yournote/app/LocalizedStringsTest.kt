package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalizedStringsTest {

    @Test
    fun `english strings have no chinese`() {
        val s = resolveStrings("en")
        assertEquals("yournote", s.appName)
        assertTrue("英文 appName 不应含中文", !s.appName.any { it in '\u4e00'..'\u9fff' })
        // 抽查几个关键 UI 文本均为英文
        assertTrue(s.settings.isNotEmpty())
        assertTrue(s.tasks.isNotEmpty())
        assertTrue(s.trash.isNotEmpty())
        assertTrue("设置项应为英文", !s.settings.any { it in '\u4e00'..'\u9fff' })
    }

    @Test
    fun `chinese strings are localized`() {
        val s = resolveStrings("zh")
        assertEquals("你的笔记", s.appName)
    }

    @Test
    fun `unknown language falls back to english`() {
        val s = resolveStrings("fr")
        assertEquals("yournote", s.appName)
    }

    @Test
    fun `system language resolves to chinese or english`() {
        val s = resolveStrings("system")
        assertTrue("system 应映射到某种语言", s.appName.isNotEmpty())
    }
}
