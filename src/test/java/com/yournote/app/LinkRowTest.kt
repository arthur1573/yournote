package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * A line that is nothing but `[[links]]` is rendered as a plain link row — no
 * bullet/number marker, one link per line, a blank line between links. The
 * guard against turning ordinary prose that merely mentions a link into a link
 * row is what keeps the note's own sentences intact.
 */
class LinkRowTest {

    @Test
    fun numberedTocEntryIsALinkRow() {
        val row = linkListLinks("1. [[📚 高性价比人生指南·01 开篇]]")
        assertEquals(listOf("[[📚 高性价比人生指南·01 开篇]]"), row)
    }

    @Test
    fun bulletEntryDropsItsMarker() {
        val row = linkListLinks("- [[读书笔记]]")
        assertEquals(listOf("[[读书笔记]]"), row)
    }

    @Test
    fun severalLinksOnOneLineStaySeparate() {
        val row = linkListLinks("1. [[甲]] [[乙]]")
        assertEquals(listOf("[[甲]]", "[[乙]]"), row)
    }

    @Test
    fun proseThatMentionsALinkIsNotALinkRow() {
        assertNull(linkListLinks("参见 [[读书笔记]] 第二节"))
        assertNull(linkListLinks("- [[读书笔记]] 里有详细说明"))
        assertNull(linkListLinks("[[读书笔记]]（补充）"))
    }

    @Test
    fun plainAndBrokenTextIsIgnored() {
        assertNull(linkListLinks("普通的一段文字"))
        assertNull(linkListLinks("- 没有链接的条目"))
        assertNull(linkListLinks("[[未闭合"))
    }
}
