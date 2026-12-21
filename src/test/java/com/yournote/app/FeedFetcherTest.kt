package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Adding an RSS feed failed for every input, so these tests pin down the
 * parts that fail before any network call: URL normalization, feed detection,
 * HTML discovery, and the two feed dialects.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FeedFetcherTest {

    @Test
    fun `parse keeps every entry from the real ruan atom feed`() {
        val xml = javaClass.classLoader!!.getResourceAsStream("atom_ruanyifeng.xml")!!
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val parsed = FeedFetcher.parse(xml)
        assertEquals(3, parsed.articles.size)
        assertTrue(parsed.articles.all { it.link.startsWith("http") })
    }

    @Test
    fun `parse reads rss 2_0 items with title link and description`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel>
              <title>煎蛋</title>
              <item>
                <title>第一篇</title>
                <link>https://jandan.net/p/1</link>
                <description>&lt;p&gt;摘要&lt;/p&gt;</description>
              </item>
              <item>
                <title>第二篇</title>
                <link>https://jandan.net/p/2</link>
                <description>纯文本</description>
              </item>
            </channel></rss>
        """.trimIndent()

        val parsed = FeedFetcher.parse(xml)
        assertEquals("煎蛋", parsed.title)
        assertEquals(2, parsed.articles.size)
        assertEquals("第一篇", parsed.articles[0].title)
        assertEquals("https://jandan.net/p/1", parsed.articles[0].link)
        assertEquals("摘要", parsed.articles[0].summary)
        assertEquals("纯文本", parsed.articles[1].summary)
    }

    @Test
    fun `parse reads atom entries and prefers the alternate link`() {
        val xml = """
            <feed xmlns="http://www.w3.org/2005/Atom">
              <title>Atom 源</title>
              <entry>
                <title>条目一</title>
                <link rel="self" href="https://example.com/self/1"/>
                <link rel="alternate" href="https://example.com/post/1"/>
                <summary>说明</summary>
              </entry>
            </feed>
        """.trimIndent()

        val parsed = FeedFetcher.parse(xml)
        assertEquals("Atom 源", parsed.title)
        assertEquals(1, parsed.articles.size)
        assertEquals("条目一", parsed.articles[0].title)
        // rel="self" must not win over rel="alternate".
        assertEquals("https://example.com/post/1", parsed.articles[0].link)
    }

    @Test
    fun `normalizeUrl accepts scheme-less input and feed pseudo scheme`() {
        assertEquals("https://example.com/rss.xml", FeedFetcher.normalizeUrl("example.com/rss.xml"))
        assertEquals("https://example.com/rss", FeedFetcher.normalizeUrl("  feed://example.com/rss "))
        assertEquals("http://example.com/rss", FeedFetcher.normalizeUrl("http://example.com/rss"))
        assertEquals("https://example.com/rss", FeedFetcher.normalizeUrl("\"https://example.com/rss\""))
    }

    @Test
    fun `normalizeUrl rejects empty and non web schemes`() {
        for (bad in listOf("", "   ", "javascript:alert(1)", "ftp://example.com/f")) {
            try {
                FeedFetcher.normalizeUrl(bad)
                fail("expected rejection for: $bad")
            } catch (expected: FeedFetcher.FeedException) {
                assertNotNull(expected.message)
            }
        }
    }

    @Test
    fun `discoverFeedUrl finds the advertised rss link on a page`() {
        val html = """
            <!doctype html><html><head>
              <link rel="stylesheet" href="/style.css">
              <link rel="alternate" type="application/rss+xml" title="RSS" href="/feed.xml">
            </head><body>hi</body></html>
        """.trimIndent()

        assertEquals(
            "https://example.com/feed.xml",
            FeedFetcher.discoverFeedUrl(html, "https://example.com/blog/")
        )
        assertNull(FeedFetcher.discoverFeedUrl("<html><head></head></html>", "https://example.com/"))
    }

    @Test
    fun `tryParse returns null for a web page instead of misreading it`() {
        val html = "<!doctype html><html><head><title>首页</title></head><body>x</body></html>"
        assertNull(FeedFetcher.tryParse(html))

        val rss = "<rss><channel><title>t</title><item><title>a</title></item></channel></rss>"
        assertNotNull(FeedFetcher.tryParse(rss))
        assertTrue(FeedFetcher.tryParse(rss)!!.articles.size == 1)
    }
}
