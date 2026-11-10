package com.yournote.app

import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.util.zip.GZIPOutputStream

/**
 * Exercises the real HTTP path against a local server: redirect handling,
 * gzip bodies, and discovering a feed from a site page. Without this, the
 * parsing tests alone would still pass while "add feed" kept failing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FeedFetcherFetchTest {

    private lateinit var server: HttpServer
    private var port = 0

    private val feedXml = """
        <?xml version="1.0" encoding="UTF-8"?>
        <rss version="2.0"><channel>
          <title>本地测试源</title>
          <item><title>文章一</title><link>https://example.com/a</link><description>摘要</description></item>
        </channel></rss>
    """.trimIndent()

    @Before
    fun startServer() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        port = server.address.port

        server.createContext("/feed.xml") { ex ->
            val body = feedXml.toByteArray()
            ex.responseHeaders.add("Content-Type", "application/rss+xml; charset=utf-8")
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }

        server.createContext("/gzip.xml") { ex ->
            val out = ByteArrayOutputStream()
            GZIPOutputStream(out).use { it.write(feedXml.toByteArray()) }
            val body = out.toByteArray()
            ex.responseHeaders.add("Content-Type", "application/rss+xml")
            ex.responseHeaders.add("Content-Encoding", "gzip")
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }

        server.createContext("/redirect") { ex ->
            ex.responseHeaders.add("Location", "/feed.xml")
            ex.sendResponseHeaders(302, -1)
            ex.close()
        }

        server.createContext("/") { ex ->
            // "/" also catches unknown paths, so answer those with a real 404
            // instead of pretending every address is the blog home page.
            if (ex.requestURI.path != "/") {
                ex.sendResponseHeaders(404, -1)
                ex.close()
                return@createContext
            }
            val html = """
                <!doctype html><html><head>
                  <link rel="alternate" type="application/rss+xml" href="/feed.xml">
                </head><body>blog</body></html>
            """.trimIndent().toByteArray()
            ex.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
            ex.sendResponseHeaders(200, html.size.toLong())
            ex.responseBody.use { it.write(html) }
        }

        server.start()
    }

    @After
    fun stopServer() {
        server.stop(0)
    }

    @Test
    fun `fetch reads a plain xml feed`() {
        val parsed = FeedFetcher.fetch("http://127.0.0.1:$port/feed.xml")
        assertEquals("本地测试源", parsed.title)
        assertEquals(1, parsed.articles.size)
        assertEquals("文章一", parsed.articles[0].title)
    }

    @Test
    fun `fetch follows a redirect to the feed`() {
        val parsed = FeedFetcher.fetch("http://127.0.0.1:$port/redirect")
        assertEquals("本地测试源", parsed.title)
        assertEquals(1, parsed.articles.size)
    }

    @Test
    fun `fetch decompresses a gzipped feed`() {
        val parsed = FeedFetcher.fetch("http://127.0.0.1:$port/gzip.xml")
        assertEquals("本地测试源", parsed.title)
    }

    @Test
    fun `fetch discovers the feed advertised by a site page`() {
        // A user pasting the blog URL, not the feed URL: the page points at /feed.xml.
        val parsed = FeedFetcher.fetch("http://127.0.0.1:$port/")
        assertEquals("本地测试源", parsed.title)
        assertEquals(1, parsed.articles.size)
    }

    @Test
    fun `fetch reports a readable error for a missing address`() {
        try {
            FeedFetcher.fetch("http://127.0.0.1:$port/nothing-here.xml")
            throw AssertionError("expected FeedException")
        } catch (e: FeedFetcher.FeedException) {
            assertTrue("message should mention the status: ${e.message}", e.message!!.contains("404"))
        }
    }
}
