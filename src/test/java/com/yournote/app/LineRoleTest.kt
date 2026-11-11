package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A tap on the note body only changes the selection, but the editor writes the
 * block back. These checks pin down that the line role survives that write:
 * a heading must stay a heading and a list item must stay a bullet.
 */
class LineRoleTest {

    @Test
    fun `h1 h2 h3 keep their level`() {
        assertEquals(1, markdownLineRole("# 标题").heading)
        assertEquals(2, markdownLineRole("## 小标题").heading)
        assertEquals(3, markdownLineRole("### 更小").heading)
    }

    @Test
    fun `dash and numbered items are bullets`() {
        assertTrue(markdownLineRole("- 一项").bullet)
        assertTrue(markdownLineRole("* 星号项").bullet)
        assertTrue(markdownLineRole("1. 编号项").bullet)
    }

    @Test
    fun `plain body text stays plain`() {
        assertEquals(0, markdownLineRole("路上：系好安全带").heading)
        assertFalse(markdownLineRole("路上：系好安全带").bullet)
        assertFalse(markdownLineRole("路上：系好安全带").quote)
    }

    @Test
    fun `quote lines are quotes`() {
        assertTrue(markdownLineRole("> 引用一句").quote)
        assertFalse(markdownLineRole("> 引用一句").bullet)
    }

    @Test
    fun `multi line text is never a heading or bullet`() {
        assertEquals(0, markdownLineRole("# 标题\n第二行").heading)
        assertFalse(markdownLineRole("- 一项\n- 另一项").bullet)
    }

    @Test
    fun `hash inside a sentence is not a heading`() {
        assertEquals(0, markdownLineRole("正文里提到 #tag 不算标题").heading)
    }
}
