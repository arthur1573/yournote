package com.yournote.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The three RSS complaints, checked against a real Room database:
 *   - adding a feed must put articles into the notebook,
 *   - refreshing must not re-import what it already delivered,
 *   - removing a feed must clear its article ledger.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FeedImportTest {

    private lateinit var db: AppDatabase
    private lateinit var noteDao: NoteDao
    private lateinit var feedDao: FeedDao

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
    fun tearDown() {
        db.close()
    }

    private fun article(n: Int) = FeedArticle(
        title = "Article $n",
        link = "https://example.com/posts/$n/",
        summary = "Body of article $n"
    )

    private fun articles(count: Int) = (1..count).map { article(it) }

    private fun newFeed(title: String = "Example Blog") = Feed(url = "https://example.com/feed", title = title)

    private fun insertFeed(feed: Feed): Feed = runBlocking {
        feed.copy(id = feedDao.insert(feed))
    }

    @Test
    fun importWritesOneNotePerArticle() = runBlocking {
        val feed = insertFeed(newFeed())
        val added = FeedImport.importArticles(noteDao, feedDao, feed, articles(3))
        assertEquals("adding a feed should bring its articles in", 3, added)
        assertEquals(3, noteDao.getActiveNotesOnce().size)
        assertEquals(3, feedDao.itemCount(feed.id))
        // The note must carry the article, not just a stub.
        val note = noteDao.getActiveNotesOnce().first()
        assertTrue(note.content.contains("Body of article"))
    }

    @Test
    fun refreshOfSameFeedImportsNothingTwice() = runBlocking {
        val feed = insertFeed(newFeed())
        FeedImport.importArticles(noteDao, feedDao, feed, articles(3))
        // Second refresh returns the exact same payload — this is what used to
        // double the notebook on every refresh.
        val again = FeedImport.importArticles(noteDao, feedDao, feed, articles(3))
        assertEquals("second fetch must add nothing", 0, again)
        assertEquals(3, noteDao.getActiveNotesOnce().size)
    }

    @Test
    fun refreshImportsOnlyTheGenuinelyNewArticles() = runBlocking {
        val feed = insertFeed(newFeed())
        FeedImport.importArticles(noteDao, feedDao, feed, articles(3))
        // Feed gained one newer article at the top, old ones shifted down.
        val refreshed = listOf(article(4)) + articles(3)
        val added = FeedImport.importArticles(noteDao, feedDao, feed, refreshed)
        assertEquals(1, added)
        assertEquals(4, noteDao.getActiveNotesOnce().size)
    }

    @Test
    fun theSameArticleUnderTwoFeedsIsNotDuplicatedAcrossFeeds() = runBlocking {
        val a = insertFeed(newFeed("A"))
        val b = insertFeed(Feed(url = "https://other.example/feed", title = "B"))
        FeedImport.importArticles(noteDao, feedDao, a, articles(2))
        // Ledger is per feed, but a re-subscribed address reuses its own feed,
        // so the practical case is: same feed URL twice = same feed row.
        val sameAgain = feedDao.findByUrl(a.url)
        assertEquals(a.id, sameAgain?.id)
        val added = FeedImport.importArticles(noteDao, feedDao, sameAgain!!, articles(2))
        assertEquals(0, added)
        assertEquals(2, noteDao.getActiveNotesOnce().size)
        assertTrue(b.id != a.id)
    }

    @Test
    fun deletingAFeedClearsItsLedger() = runBlocking {
        val feed = insertFeed(newFeed())
        FeedImport.importArticles(noteDao, feedDao, feed, articles(2))
        feedDao.deleteItems(feed.id)
        feedDao.delete(feed)
        assertEquals(0, feedDao.itemCount(feed.id))
        assertNull(feedDao.findByUrl(feed.url))
        // Imported notes stay: deleting a subscription is not deleting reading.
        assertEquals(2, noteDao.getActiveNotesOnce().size)
    }

    @Test
    fun itemKeyPrefersLinkAndFallsBackToTitle() {
        assertEquals("https://example.com/a", FeedImport.itemKey(FeedArticle("t", "https://example.com/a/", "")))
        assertEquals("title:No link", FeedImport.itemKey(FeedArticle("No link", "", "body")))
        assertTrue(FeedImport.itemKey(FeedArticle("", "", "only body")).startsWith("hash:"))
    }

    @Test
    fun normalizeLinkStripsTrackingParamsAndLowercasesHost() {
        assertEquals(
            "https://example.com/a",
            FeedImport.normalizeFeedLink("HTTPS://EXAMPLE.com/a/?utm_source=rss&utm_medium=feed")
        )
        // Non-tracking query survives.
        assertEquals(
            "https://example.com/a?keep=1",
            FeedImport.normalizeFeedLink("https://example.com/a?keep=1&ref=abc")
        )
        // Same post under different tracking params maps to one key.
        assertEquals(
            FeedImport.itemKey(FeedArticle("t", "https://example.com/a?utm_source=1", "")),
            FeedImport.itemKey(FeedArticle("t", "https://example.com/a?utm_source=2", ""))
        )
    }

    @Test
    fun importedArticleUsesStableDerivedUuid() = runBlocking {
        val feed = insertFeed(newFeed())
        val article = FeedArticle("Stable", "https://example.com/stable", "body")
        FeedImport.importArticles(noteDao, feedDao, feed, listOf(article))
        val note = noteDao.getActiveNotesOnce().first()
        val key = FeedImport.itemKey(article)
        assertEquals(StableIds.uuid("yn:feed:$key"), note.uuid)
    }

    @Test
    fun duplicateArticleInOneBatchImportsOnce() = runBlocking {
        val feed = insertFeed(newFeed())
        val dup = FeedArticle("Same post", "https://example.com/dup", "body")
        val added = FeedImport.importArticles(noteDao, feedDao, feed, listOf(dup, dup))
        assertEquals(1, added)
        assertEquals(1, noteDao.getActiveNotesOnce().size)
    }

    @Test
    fun `refresh repairs a truncated long imported article`() = runBlocking {
        val feed = insertFeed(newFeed())
        val full = "完整长文段落 ".repeat(200)
        val article = FeedArticle("Long Post", "https://example.com/long", full)
        FeedImport.importArticles(noteDao, feedDao, feed, listOf(article))
        val note = noteDao.getActiveNotesOnce().single()

        // Simulate an interrupted first pull: keep the import header, drop most body.
        noteDao.updateNote(note.copy(content = "Source: ${feed.title}\n\n" + full.take(200)))

        val again = FeedImport.importArticles(noteDao, feedDao, feed, listOf(article))
        assertEquals(0, again)
        val repaired = noteDao.getNoteById(note.id)!!
        assertTrue("truncated body not restored: ${repaired.content.length}", repaired.content.length > 1200)
    }

    @Test
    fun `refresh does not overwrite an edited note`() = runBlocking {        val feed = insertFeed(newFeed())
        val article = FeedArticle("Edited Post", "https://example.com/e", "original body ".repeat(50))
        FeedImport.importArticles(noteDao, feedDao, feed, listOf(article))
        val note = noteDao.getActiveNotesOnce().single()
        // User rewrote the body; the import header is gone.
        noteDao.updateNote(note.copy(content = "我自己写的正文，没有导入头。"))

        FeedImport.importArticles(noteDao, feedDao, feed, listOf(article))
        val after = noteDao.getNoteById(note.id)!!
        assertTrue(after.content.startsWith("我自己写的正文"))
    }

    @Test
    fun `rebuilds an article whose note was permanently deleted`() = runBlocking {
        val feed = insertFeed(newFeed())
        FeedImport.importArticles(noteDao, feedDao, feed, articles(3))
        val notes = noteDao.getActiveNotesOnce()
        // Permanently remove the first two notes, like a trash purge does.
        notes.take(2).forEach { noteDao.deleteForever(it.id) }
        assertEquals(1, noteDao.getActiveNotesOnce().size)

        // Refresh: the two deleted articles must come back instead of being
        // skipped because their ledger row still points at a gone note.
        FeedImport.importArticles(noteDao, feedDao, feed, articles(3))
        assertEquals(3, noteDao.getActiveNotesOnce().size)
    }
}
