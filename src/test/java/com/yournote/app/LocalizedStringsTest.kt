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

    /** The English UI must be Chinese-free everywhere, not just on the three
     *  fields spot-checked above — the import screen alone has 40+ strings. */
    @Test
    fun `no english string contains chinese anywhere`() {
        val s = resolveStrings("en")
        val checked = Strings::class.java.declaredFields
            .filter { it.type == String::class.java }
            .mapNotNull { f ->
                f.isAccessible = true
                (f.get(s) as? String)?.takeIf { it.isNotEmpty() }?.let { f.name to it }
            }
        // Guard against a silently empty sweep (e.g. reflection returning
        // nothing): the English bundle really does carry hundreds of strings.
        assertTrue("只扫到 ${checked.size} 条，反射没生效", checked.size > 200)
        val offenders = checked
            .filter { (_, v) -> v.any { it in '\u4e00'..'\u9fff' } }
            .map { (name, v) -> "$name = $v" }
        assertTrue(
            "英文界面里仍有中文字段:\n" + offenders.joinToString("\n"),
            offenders.isEmpty()
        )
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
