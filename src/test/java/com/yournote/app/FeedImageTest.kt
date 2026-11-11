package com.yournote.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Feed bodies used to print `![](https://…)` as literal text because the
 * renderer only knows local `[img:file]` marks. These tests pin the rewrite
 * that turns remote pictures into marks (and drops the ones that fail).
 */
class FeedImageTest {

    @Test
    fun `remote image becomes a local mark`() = runBlocking {
        val body = "封面图\n\n![](https://example.com/a.png)\n\n正文段落"
        val out = FeedImport.embedRemoteImages(body) { "img_1.jpg" }
        assertTrue(out.contains("[img:img_1.jpg]"))
        assertFalse("remote URL must not survive as text", out.contains("https://example.com/a.png"))
        assertTrue(out.contains("正文段落"))
    }

    @Test
    fun `failed download is dropped instead of printed`() = runBlocking {
        val body = "段落一\n\n![](https://example.com/broken.png)\n\n段落二"
        val out = FeedImport.embedRemoteImages(body) { null }
        assertFalse(out.contains("!["))
        assertFalse(out.contains("broken.png"))
        assertTrue(out.contains("段落一"))
        assertTrue(out.contains("段落二"))
        assertFalse("no triple blank line", out.contains("\n\n\n"))
    }

    @Test
    fun `same url in one article is fetched once`() = runBlocking {
        var calls = 0
        val body = "![](https://example.com/x.png)\n![](https://example.com/x.png)"
        val out = FeedImport.embedRemoteImages(body) { calls++; "img_x.jpg" }
        assertEquals(1, calls)
        assertEquals(2, Regex("\\[img:img_x.jpg\\]").findAll(out).count())
    }

    @Test
    fun `image count per note is capped`() = runBlocking {
        val body = (1..20).joinToString("\n") { "![](https://example.com/$it.png)" }
        val out = FeedImport.embedRemoteImages(body) { "img_$it.jpg" }
        assertEquals(FeedImport.MAX_IMAGES_PER_NOTE, Regex("\\[img:").findAll(out).count())
    }

    @Test
    fun `body without images is returned untouched`() = runBlocking {
        var calls = 0
        val body = "只有文字，没有图片"
        val out = FeedImport.embedRemoteImages(body) { calls++; "x.jpg" }
        assertEquals(body, out)
        assertEquals(0, calls)
    }
}
