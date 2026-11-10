package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Import text extraction: a page must land in the note as readable text.
 * Robolectric is required — org.json is not mocked on plain JVM.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ArticleExtractorTest {

    private fun biliPage(): String = """
        <!DOCTYPE html><html><head><title>可怜狗宝典3006</title></head><body>
        <script>window.__INITIAL_STATE__={"detail":{"modules":[
          {"module_type":"MODULE_TYPE_TITLE","module_title":{"text":"可怜狗宝典3006"}},
          {"module_type":"MODULE_TYPE_AUTHOR","module_author":{"name":"poordogtip","pub_time":"编辑于 2026年11月09日 18:49"}},
          {"module_type":"MODULE_TYPE_CONTENT","module_content":{"paragraphs":[
            {"para_type":1,"text":{"nodes":[{"type":"TEXT_NODE_TYPE_WORD","word":{"words":"第一段：人生是一连串判断题。\n"}}]}},
            {"para_type":1,"text":{"nodes":[{"type":"TEXT_NODE_TYPE_WORD","word":{"words":"第二段：别硬扛。\n"}}]}}
          ]}}
        ]},isMac:undefined};</script></body></html>
    """.trimIndent()

    @Test
    fun `bilibili opus is unwrapped into plain paragraphs`() {
        val page = biliPage()
        val article = ArticleExtractor.extract(page, "https://www.bilibili.com/opus/123")
        assertNotNull(article)
        article!!
        assertEquals("可怜狗宝典3006", article.title)
        assertTrue(article.body.contains("第一段：人生是一连串判断题。"))
        assertTrue(article.body.contains("第二段：别硬扛。"))
        assertTrue(article.body.contains("poordogtip"))
        // No raw markup may survive into the note.
        assertFalse(article.body.contains("<script"))
        assertFalse(article.body.contains("__INITIAL_STATE__"))
        assertFalse(article.body.contains("MODULE_TYPE"))
    }

    @Test
    fun `generic html drops scripts and decodes entities`() {
        val html = """
            <html><head><title>一篇 文章</title><style>p{color:red}</style></head>
            <body><h1>标题</h1><p>第一段&nbsp;文字 &amp; 符号 &#39;quoted&#39;</p>
            <ul><li>条目一</li><li>条目二</li></ul>
            <script>var x = 1;</script><p>第二段</p></body></html>
        """.trimIndent()
        val text = ArticleExtractor.htmlToText(html)
        assertTrue(text.contains("标题"))
        assertTrue(text.contains("第一段 文字 & 符号 'quoted'"))
        assertTrue(text.contains("- 条目一"))
        assertTrue(text.contains("第二段"))
        assertFalse(text.contains("var x"))
        assertFalse(text.contains("color:red"))
        assertFalse(text.contains("<p>"))
    }

    @Test
    fun `plain markdown passes through untouched`() {
        val md = "# 标题\n\n正文一段。"
        val article = ArticleExtractor.extract(md, "https://raw.githubusercontent.com/x/y/main/README.md")
        assertEquals(md, article!!.body)
    }

    @Test
    fun `non bilibili host skips the state parser`() {
        // Same bootstrap payload, different host: the page must go through the
        // plain HTML path instead of the bilibili JSON unwrapper.
        val page = biliPage().replace(
            "<script>window.__INITIAL_STATE__=",
            "<p>普通页面正文</p><script>window.__INITIAL_STATE__="
        )
        val article = ArticleExtractor.extract(page, "https://example.com/post")
        assertNotNull(article)
        val body = article!!.body
        assertTrue(body.contains("普通页面正文"))
        assertFalse(body.contains("MODULE_TYPE"))
        assertFalse(body.contains("第一段"))
    }
}
