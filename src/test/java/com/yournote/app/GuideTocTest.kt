package com.yournote.app

import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 人生指南导入的目录排版与正文粗体清理。 */
class GuideTocTest {

    private fun oldToc(chapters: Int): String {
        val sb = StringBuilder("高性价比人生指南 · 完整版（$chapters 章）\n")
        sb.append("同步状态：已是最新 · 上次同步 2026-11-11 10:00\n")
        sb.append("点击章节名跳转到对应笔记。\n")
        for (i in 1..chapters) {
            val title = "📚 高性价比人生指南·%02d 章节%d".format(i, i)
            // 旧模板：编号与标题在同一行重复两遍
            sb.append("$i. [[$title]] $i. 章节$i\n")
        }
        sb.append("\n---\n来源（Source）：asset://book/index.json")
        return sb.toString()
    }

    @Test
    fun tocIsOneBareLinkPerChapter() {
        val repaired = ImportSources.repairTocBody(oldToc(5))
        assertNotNull(repaired)
        val text = repaired!!
        val links = Regex("\\[\\[(📚[ \\u00a0]高性价比人生指南·[0-9]{2}[^\\]\\n]*)\\]\\]")
            .findAll(text).map { it.groupValues[1] }.toList()
        assertEquals(5, links.size)
        // 每章只出现一次，且不再有 "1. [[…]] 1. …" 这种重复
        assertTrue(text.contains("章节1"))
        assertEquals(1, Regex("章节1").findAll(text).count())
        assertTrue(text.contains("来源（Source）："))
        // 同步状态改为标签下方的一枚 chip 渲染，正文里不再有这一行
        assertTrue(!text.contains("同步状态："))
        // 目录里不再有列表编号：编号是章节名自带的
        assertTrue(!Regex("^(\\d+)\\. \\[\\[").containsMatchIn(text))
        // 每章之间空一行，不要挤成一段
        val lines = text.lines()
        val linkTops = lines.withIndex().filter { it.value.startsWith("[[") }.map { it.index }
        assertEquals(5, linkTops.size)
        assertTrue(linkTops.zipWithNext().all { (a, b) -> b == a + 2 })
    }

    @Test
    fun tocRowShowsShortChapterName() {
        val long = "📚 高性价比人生指南·01 不要早死"
        assertEquals("01 不要早死", shortLinkName(long))
        // 普通名字不缩短
        assertEquals("读书笔记", shortLinkName("读书笔记"))
        assertEquals("项目·记录", shortLinkName("项目·记录"))
    }

    @Test
    fun repairStripsWholeParagraphBold() {
        val boldBody = "# 1. 不要早死\n\n**这一节讲三件事：车祸、火灾、中毒。**\n\n**成本那一栏是粗略估计。**\n"
        val repaired = ImportSources.repairGuideBold(
            "[[${ImportSources.GUIDE_TOC_TITLE}]] · 返回目录\n\n$boldBody"
        )
        assertNotNull(repaired)
        assertTrue(!repaired!!.contains("**"))
        assertTrue(repaired.contains("这一节讲三件事"))
    }

    @Test
    fun ordinaryNoteIsNotTouched() {
        assertNull(ImportSources.repairTocBody("普通笔记\n[[另一篇笔记]]\n"))
        assertNull(ImportSources.repairGuideBold("普通笔记\n**加粗**\n"))
    }

    @Test
    fun builtInChapterBodyHasNoBoldMarkers() {
        val raw = File("content/book/01.md").readText()
        val ch = ImportSources.Chapter("01", "book/01.md", "不要早死", "asset://book/01.md")
        val body = ImportSources.buildChapterBody(ch, raw, "asset://book/index.json")
        assertTrue(body.startsWith("[[${ImportSources.GUIDE_TOC_TITLE}]]"))
        assertTrue(!body.contains("**"))
        // 正文文本仍在（不是被整段删掉）
        assertTrue(body.contains("这一节讲三件事"))
    }
}
