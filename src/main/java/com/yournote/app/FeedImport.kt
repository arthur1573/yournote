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

    /** Per-fetch article count, tunable from the remote config (`feedPerFetch`). */
    internal fun perFetch(): Int =
        RemoteConfig.numberInt("feedPerFetch", 1, 50, PER_FETCH.toLong())

    /** A note body below this length is a title-only stub that never got content. */
    private const val STUB_MAX_CHARS = 600

    /** How many pictures one imported article may pull down. */
    const val MAX_IMAGES_PER_NOTE = 12

    /** Markdown image emitted by [ArticleExtractor.htmlToText] for `<img src>`. */
    private val REMOTE_IMAGE = Regex("!\\[\\]\\((https?://[^)\\s]+)\\)")

    /**
     * Replaces `![](http…)` lines with local image marks so the note renders
     * the picture offline (and under E2EE) instead of printing a dead URL.
     * A URL that fails to load is dropped rather than kept as stray text.
     */
    internal suspend fun embedRemoteImages(
        text: String,
        load: suspend (String) -> String?
    ): String {
        if (!text.contains("![")) return text
        val sb = StringBuilder(text.length)
        val cache = HashMap<String, String?>()
        var last = 0
        var kept = 0
        for (m in REMOTE_IMAGE.findAll(text)) {
            sb.append(text, last, m.range.first)
            last = m.range.last + 1
            if (kept >= MAX_IMAGES_PER_NOTE) continue
            val url = m.groupValues[1]
            if (!cache.containsKey(url)) {
                cache[url] = try {
                    load(url)
                } catch (_: Exception) {
                    null
                }
            }
            val name = cache[url]
            if (!name.isNullOrBlank()) {
                sb.append("[img:").append(name).append(']')
                kept++
            }
        }
        sb.append(text, last, text.length)
        // Dropped pictures can leave a run of blank lines behind.
        return sb.toString().replace(Regex("\n{3,}"), "\n\n")
    }

    /**
     * Query keys that only carry tracking/session identity and never identify
     * an article. Two fetches of the same post can differ only here, so keeping
     * them in the dedupe key made the same article arrive a second time.
     */
    private val TRACKING_PARAMS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "ref", "from", "source", "spm", "fbclid", "gclid", "mc_cid", "mc_eid",
        "feed", "share", "fromsource"
    )

    /** Normalizes a link so the same post maps to one stable dedupe key. */
    internal fun normalizeFeedLink(link: String): String {
        val raw = link.trim()
        if (raw.isEmpty()) return ""
        val schemeIdx = raw.indexOf("://")
        if (schemeIdx < 0) return raw.trimEnd('/')
        val scheme = raw.substring(0, schemeIdx).lowercase()
        val rest = raw.substring(schemeIdx + 3)
        val slashIdx = rest.indexOf('/')
        val hostPart = if (slashIdx >= 0) rest.substring(0, slashIdx) else rest
        val pathPart = if (slashIdx >= 0) rest.substring(slashIdx) else ""
        val qIdx = pathPart.indexOf('?')
        val path = if (qIdx >= 0) pathPart.substring(0, qIdx) else pathPart
        val query = if (qIdx >= 0) pathPart.substring(qIdx + 1) else ""
        val kept = query.split('&')
            .filter { it.substringBefore('=').lowercase() !in TRACKING_PARAMS }
            .joinToString("&")
        val host = hostPart.lowercase().trimEnd('.')
        var out = "$scheme://$host${path.trimEnd('/')}"
        if (kept.isNotEmpty()) out += "?$kept"
        return out
    }

    /** Stable identity of an article: its link, else its title, else a digest. */
    fun itemKey(article: FeedArticle): String {
        val link = normalizeFeedLink(article.link)
        if (link.isNotEmpty()) return link
        val title = article.title.trim().replace(Regex("\\s+"), " ")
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
        val builtin = ShiyeFeed.matches(feed.url) || WylFeed.matches(feed.url)
        return buildString {
            append("Source: ").append(if (feed.title.isBlank()) feed.url else feed.title)
            // The built-in source keeps no website address in the note body.
            if (!builtin && a.link.isNotBlank()) append('\n').append(a.link)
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
        limit: Int = perFetch(),
        encrypt: (Note) -> Note = { it },
        loadImage: (suspend (String) -> String?)? = null,
        // On a bulk refresh, skip pulling embedded pictures inline: the image
        // downloads were the biggest delay. Kept as remote `![](http…)` text and
        // upgraded by [backfillImages] on the next refresh. A fresh subscription
        // still embeds images immediately, so the first look is complete.
        embedImages: Boolean = true
    ): Int {
        var added = 0
        val now = System.currentTimeMillis()
        // Same batch: a source that lists one post twice, or a parser that
        // emits it twice, must still land as a single note.
        val seen = HashSet<String>()
        for (a in articles.take(limit)) {
            val key = itemKey(a)
            if (!seen.add(key)) continue
            val title = a.title.trim().ifBlank { a.link.trim() }.ifBlank { "(untitled)" }
            val body = articleBody(feed, a).let { text ->
                if (loadImage != null && embedImages) embedRemoteImages(text, loadImage) else text
            }
            val note = Note(
                title = title,
                content = body,
                timestamp = now,
                uuid = StableIds.uuid("yn:feed:$key")
            )
            // The insert is the dedupe gate: a conflict means this article is old.
            val slot = feedDao.insertItem(
                FeedItem(feedId = feed.id, itemKey = key, addedAt = now)
            )
            if (slot == -1L) {
                // Already delivered — but it may have been imported back when the
                // parser only kept the teaser, or the first pull was interrupted
                // halfway. Refresh that stale/truncated body in place.
                val reusable = backfillBody(noteDao, feedDao, feed, a, key, body, encrypt)
                if (!reusable) {
                    // The note behind this ledger row was permanently deleted.
                    // Rebuild the article instead of skipping it forever.
                    feedDao.insertItem(FeedItem(feedId = feed.id, itemKey = key, addedAt = now))
                    val noteId = noteDao.insertNote(encrypt(note))
                    feedDao.bindItemNote(feed.id, key, noteId)
                    added++
                } else if (loadImage != null) {
                    backfillImages(noteDao, feedDao, key, feed, loadImage, encrypt)
                }
                continue
            }
            val noteId = noteDao.insertNote(encrypt(note))
            feedDao.bindItemNote(feed.id, key, noteId)
            added++
        }
        return added
    }

    /**
     * Refreshes the body of an earlier import. Two shapes are repaired:
     *
     *  - Title-only stub: a short note whose tail matches the article teaser
     *    (the old parser kept the summary).
     *  - Truncated long article: the first pull was interrupted (or an older
     *    build dropped part of the body), so the local note holds only a
     *    fraction of the current article.
     *
     * Protection against overwriting hand-written notes: the local body must
     * still start with the import header `Source: ` — a note the user edited
     * usually loses that header. Anything beyond that is left alone.
     *
     * @return true when an existing note is still usable; false when the ledger
     * row points at a missing note and the article must be rebuilt.
     */
    private suspend fun backfillBody(
        noteDao: NoteDao,
        feedDao: FeedDao,
        feed: Feed,
        a: FeedArticle,
        key: String,
        body: String,
        encrypt: (Note) -> Note
    ): Boolean {
        val item = feedDao.findItem(feed.id, key) ?: return true
        if (item.noteId <= 0) {
            feedDao.deleteItem(feed.id, key)
            return false
        }
        val note = noteDao.getNoteById(item.noteId.toInt()) ?: run {
            // The note was permanently deleted but the ledger row survived.
            // Drop the stale row so the article can be imported again.
            feedDao.deleteItem(feed.id, key)
            return false
        }
        if (!note.content.startsWith("Source: ")) return true
        if (body.length <= note.content.length) return true

        val tail = note.content.substringAfter("\n\n", "").trim()
        val isStub = note.content.length < STUB_MAX_CHARS && tail == a.summary.trim()
        // Local body is less than 70% of the freshly fetched article: treat it
        // as a truncated pull rather than a deliberate trim.
        val isTruncated = note.content.length < (body.length * 0.7)
        if (!isStub && !isTruncated) return true

        noteDao.updateNote(
            encrypt(note.copy(content = body, updatedAt = System.currentTimeMillis()))
        )
        return true
    }

    /**
     * Notes imported by a build that kept the remote URL as `![](http…)` text
     * get their pictures pulled in on the next refresh. Only the picture mark
     * is swapped, the rest of the note body is untouched.
     */
    private suspend fun backfillImages(
        noteDao: NoteDao,
        feedDao: FeedDao,
        key: String,
        feed: Feed,
        load: suspend (String) -> String?,
        encrypt: (Note) -> Note
    ) {
        val item = feedDao.findItem(feed.id, key) ?: return
        if (item.noteId <= 0) return
        val note = noteDao.getNoteById(item.noteId.toInt()) ?: return
        if (!note.content.startsWith("Source: ")) return
        if (!note.content.contains("![")) return
        val upgraded = embedRemoteImages(note.content, load)
        if (upgraded == note.content) return
        noteDao.updateNote(
            encrypt(note.copy(content = upgraded, updatedAt = System.currentTimeMillis()))
        )
    }
}
