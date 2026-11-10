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

    /** Stable identity of an article: its link, else its title, else a digest. */
    fun itemKey(article: FeedArticle): String {
        val link = article.link.trim().trimEnd('/')
        if (link.isNotEmpty()) return link
        val title = article.title.trim()
        if (title.isNotEmpty()) return "title:$title"
        return "hash:" + article.summary.take(160).hashCode()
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
            val body = buildString {
                append("Source: ").append(if (feed.title.isBlank()) feed.url else feed.title)
                if (a.link.isNotBlank()) append('\n').append(a.link)
                if (a.summary.isNotBlank()) append("\n\n").append(a.summary)
            }
            val note = Note(title = title, content = body, timestamp = now)
            // The insert is the dedupe gate: a conflict means this article is old.
            val slot = feedDao.insertItem(
                FeedItem(feedId = feed.id, itemKey = key, addedAt = now)
            )
            if (slot == -1L) continue
            val noteId = noteDao.insertNote(encrypt(note))
            feedDao.bindItemNote(feed.id, key, noteId)
            added++
        }
        return added
    }
}
