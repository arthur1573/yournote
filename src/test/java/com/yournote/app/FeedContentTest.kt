package com.yournote.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * "I added an RSS feed and got titles only."
 *
 * The feed used for reproduction is 阮一峰's atom.xml, whose entries carry a
 * one-line <summary> *and* the whole post in <content> as several CDATA chunks.
 * The old parser kept whichever slot filled first (the teaser) and flattened
 * the HTML to a single line, so every note looked contentless.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FeedContentTest {

    private lateinit var db: AppDatabase
    private lateinit var noteDao: NoteDao
    private lateinit var feedDao: FeedDao

    /** Shape of one ruanyifeng entry: teaser summary + multi-CDATA html content. */
    private val atom = """
        <?xml version="1.0" encoding="UTF-8"?>
        <feed xmlns="http://www.w3.org/2005/Atom">
          <title>Ruan's blog</title>
          <entry>
            <title>Weekly issue 418</title>
            <link rel="alternate" type="text/html" href="http://example.com/blog/2026/11/weekly-issue-418.html" />
            <id>tag:example.com,2026:/blog//1.2562</id>
            <summary>Here is the weekly tech digest, published on Friday....</summary>
            <content type="html">
              <![CDATA[<p>Here is the weekly tech digest, published on Friday.</p>]]>
              <![CDATA[<p>This magazine is <a href="https://example.com">open source</a>.</p>
        <h2>Cover image</h2>
        <p><img src="https://example.com/a.webp" alt="" /></p>
        <p>PARAGRAPH_MARKER the theatre under construction uses 3D printed panels.</p>]]>
            </content>
          </entry>
        </feed>
    """.trimIndent()

    /** Atom allows real child markup instead of CDATA. */
    private val xhtmlAtom = """
        <?xml version="1.0" encoding="UTF-8"?>
        <feed xmlns="http://www.w3.org/2005/Atom">
          <title>Xhtml feed</title>
          <entry>
            <title>Nested markup</title>
            <link rel="alternate" href="http://example.com/xhtml-post" />
            <content type="xhtml">
              <div xmlns="http://www.w3.org/1999/xhtml">
                <p>FIRST_PARA</p>
                <p>SECOND_PARA</p>
              </div>
            </content>
          </entry>
        </feed>
    """.trimIndent()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        noteDao = db.noteDao()
        feedDao = db.feedDao()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `atom content wins over the teaser summary`() {
        val parsed = FeedFetcher.parse(atom)
        assertEquals(1, parsed.articles.size)
        val article = parsed.articles.first()
        assertEquals("Weekly issue 418", article.title)
        assertEquals("http://example.com/blog/2026/11/weekly-issue-418.html", article.link)
        // The full post, not the one-line summary.
        assertTrue("content missing", article.contentHtml.contains("PARAGRAPH_MARKER"))
        assertTrue("multi-CDATA chunks must all be kept", article.contentHtml.contains("open source"))
        // The teaser is one sentence; the content is the post.
        assertTrue(article.contentHtml.length > 200)
        assertEquals("summary must stay the teaser", true, article.summary.length < 80)
    }

    @Test
    fun `imported note carries the whole article body`() = runBlocking {
        val feed = Feed(url = "http://example.com/atom.xml", title = "Ruan's blog")
        val feedId = feedDao.insert(feed)
        val parsed = FeedFetcher.parse(atom)
        val added = FeedImport.importArticles(noteDao, feedDao, feed.copy(id = feedId), parsed.articles)
        assertEquals(1, added)

        val note = noteDao.getActiveNotesOnce().single()
        assertTrue(note.content.startsWith("Source: Ruan's blog"))
        assertTrue("body fell back to the teaser", note.content.contains("PARAGRAPH_MARKER"))
        assertTrue("headings must survive as text", note.content.contains("Cover image"))
        // Paragraph structure: the old code collapsed everything into one line.
        assertTrue("body has no paragraph breaks", note.content.contains("\n\n"))
        assertTrue("note body is suspiciously short: ${note.content.length}", note.content.length > 200)
    }

    @Test
    fun `xhtml content keeps its paragraph text`() {
        val parsed = FeedFetcher.parse(xhtmlAtom)
        val article = parsed.articles.single()
        assertTrue(article.contentHtml.contains("FIRST_PARA"))
        assertTrue(article.contentHtml.contains("SECOND_PARA"))
    }

    @Test
    fun `latest ruan issue keeps every section after cover`() {
        val xml = javaClass.classLoader!!.getResourceAsStream("atom_ruanyifeng.xml")!!
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val parsed = FeedFetcher.parse(xml)
        val issue423 = parsed.articles.first { it.title.contains("423") }
        val body = ArticleExtractor.htmlToText(issue423.contentHtml)
        for (marker in listOf("封面图", "文章", "工具", "资源", "文摘", "言论", "往年回顾", "（完）")) {
            assertTrue("missing section: $marker", body.contains(marker))
        }
    }

    /** Real ruanyifeng.com atom.xml, saved verbatim as a fixture. */
    @Test
    fun `real ruan blog atom yields the full weekly issue`() = runBlocking {
        val xml = javaClass.classLoader!!.getResourceAsStream("atom_ruanyifeng.xml")!!
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val parsed = FeedFetcher.parse(xml)
        assertTrue("no entries parsed", parsed.articles.size >= 1)
        val article = parsed.articles.first()
        assertTrue("title missing: ${article.title}", article.title.contains("科技爱好者周刊"))
        assertTrue("link missing: ${article.link}", article.link.startsWith("http"))
        // The teaser is a single sentence; the real post spans headings, images, links.
        assertTrue("content looks like the teaser only", article.contentHtml.contains("封面图"))
        assertTrue("content length ${article.contentHtml.length}", article.contentHtml.length > 5000)

        val feed = Feed(url = "http://example.com/atom.xml", title = "阮一峰的网络日志")
        val feedId = feedDao.insert(feed)
        FeedImport.importArticles(noteDao, feedDao, feed.copy(id = feedId), parsed.articles)
        val note = noteDao.getActiveNotesOnce().first { it.title.contains("科技爱好者周刊") }
        assertTrue("note body has no headings", note.content.contains("封面图"))
        assertTrue("note body length ${note.content.length}", note.content.length > 5000)
        assertTrue("note body is one giant line", note.content.lines().size > 100)
    }

    @Test
    fun `refresh fills a title-only note imported by the old parser`() = runBlocking {
        val feed = Feed(url = "http://example.com/atom.xml", title = "Ruan's blog")
        val feedId = feedDao.insert(feed)
        val article = FeedFetcher.parse(atom).articles.single()
        val key = FeedImport.itemKey(article)

        // What the old build stored: header + teaser only.
        val stubId = noteDao.insertNote(
            Note(
                title = article.title,
                content = "Source: Ruan's blog\n${article.link}\n\n${article.summary}"
            )
        ).toInt()
        // The ledger row already exists, so a refresh sees this article as delivered.
        feedDao.insertItem(FeedItem(feedId = feedId, itemKey = key))
        feedDao.bindItemNote(feedId, key, stubId.toLong())

        val added = FeedImport.importArticles(
            noteDao, feedDao, feed.copy(id = feedId), listOf(article)
        )
        assertEquals("refresh must not create a duplicate note", 0, added)

        val note = noteDao.getNoteById(stubId)!!
        assertTrue("stub body was not upgraded", note.content.contains("PARAGRAPH_MARKER"))
        assertEquals("note count changed", 1, noteDao.getActiveNotesOnce().size)
    }
}
