package com.yournote.app

/**
 * Turns feed articles into notes, exactly once per article.
 *
 * Kept separate from [NotesViewModel] so the "no duplicate notes on refresh"
 * behaviour can be unit-tested against a plain Room database.
 */
object FeedImport {

    /** How many of the newest articles a single fetch may bring in. */
    const val PER_FETCH = 10

    /** A note body below this length is a title-only stub that never got content. */
    private const val STUB_MAX_CHARS = 600

    /** Stable identity of an article: its link, else its title, else a digest. */
    fun itemKey(article: FeedArticle): String {
        val link = article.link.trim().trimEnd('/')
        if (link.isNotEmpty()) return link
        val title = article.title.trim()
        if (title.isNotEmpty()) return "title:$title"
        return "hash:" + article.summary.take(160).hashCode()
    }

    /** Note body for one article: full post when the feed carries it, teaser otherwise. */
    internal fun articleBody(feed: Feed, a: FeedArticle): String {
        val text = if (a.contentHtml.isNotBlank()) {
            ArticleExtractor.htmlToText(a.contentHtml)
        } else {
            a.summary
        }
        return buildString {
            append("Source: ").append(if (feed.title.isBlank()) feed.url else feed.title)
            if (a.link.isNotBlank()) append('\n').append(a.link)
            if (text.isNotBlank()) append("\n\n").append(text)
        }
    }

    /**
     * Writes a note for every article this feed has not delivered yet.
     * @return number of notes actually created.
     */
    suspend fun importArticles(
        noteDao: NoteDao,
        feedDao: FeedDao,
        feed: Feed,
        articles: List<FeedArticle>,
        limit: Int = PER_FETCH,
        encrypt: (Note) -> Note = { it }
    ): Int {
        var added = 0
        val now = System.currentTimeMillis()
        for (a in articles.take(limit)) {
            val key = itemKey(a)
            val title = a.title.trim().ifBlank { a.link.trim() }.ifBlank { "(untitled)" }
            val body = articleBody(feed, a)
            val note = Note(title = title, content = body, timestamp = now)
            // The insert is the dedupe gate: a conflict means this article is old.
            val slot = feedDao.insertItem(
                FeedItem(feedId = feed.id, itemKey = key, addedAt = now)
            )
            if (slot == -1L) {
                // Already delivered — but it may have been imported back when the
                // parser only kept the teaser. Refresh that stale stub in place.
                backfillStub(noteDao, feedDao, feed, a, key, body, encrypt)
                continue
            }
            val noteId = noteDao.insertNote(encrypt(note))
            feedDao.bindItemNote(feed.id, key, noteId)
            added++
        }
        return added
    }

    /**
     * Replaces the body of an earlier title-only import with the full article.
     *
     * Deliberately narrow: only notes that still start with the import header
     * and are shorter than [STUB_MAX_CHARS] are touched, so anything the user
     * wrote or edited beyond the stub is never overwritten.
     */
    private suspend fun backfillStub(
        noteDao: NoteDao,
        feedDao: FeedDao,
        feed: Feed,
        a: FeedArticle,
        key: String,
        body: String,
        encrypt: (Note) -> Note
    ) {
        val item = feedDao.findItem(feed.id, key) ?: return
        if (item.noteId <= 0) return
        val note = noteDao.getNoteById(item.noteId.toInt()) ?: return
        if (!note.content.startsWith("Source: ")) return
        if (note.content.length >= STUB_MAX_CHARS) return
        // Only the untouched old shape is rewritten: header, then the teaser.
        // Anything else means the user already wrote in this note.
        val tail = note.content.substringAfter("\n\n", "").trim()
        if (tail != a.summary.trim()) return
        if (body.length <= note.content.length) return
        noteDao.updateNote(
            encrypt(note.copy(content = body, updatedAt = System.currentTimeMillis()))
        )
    }
}
