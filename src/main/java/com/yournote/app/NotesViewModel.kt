package com.yournote.app

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Outcome of adding a feed: a title on success, a readable reason on failure.
 *  [added] is how many articles were pulled in on the spot, [existed] whether
 *  the address was already subscribed. */
data class FeedAddResult(
    val title: String?,
    val error: String?,
    val added: Int = 0,
    val existed: Boolean = false
)

/**
 * Outcome of a full feed refresh. [added] is new articles pulled in,
 * [failed] how many sources errored or timed out, [timedOut] whether the
 * whole refresh hit its overall deadline before every source finished.
 */
data class FeedRefreshResult(
    val added: Int,
    val failed: Int,
    val timedOut: Boolean,
    val failedTitles: List<String> = emptyList()
)

class NotesViewModel(application: Application) : AndroidViewModel(application) {

    private companion object {
        const val TRASH_RETENTION_MS = 30L * 24 * 60 * 60 * 1000
        // Edits within this window collapse into one version snapshot
        // (OneNote-style edit-session granularity instead of per-keystroke).
        const val VERSION_MERGE_MS = 5L * 60 * 1000
        const val RUANYIFENG_FEED = "https://yournote-apk.pages.dev/api/ruan"
        const val RUANYIFENG_TITLE = "阮一峰的网络日志"
        // 直连 atom.xml 被源站 Cloudflare 风控拦截（403），仅用于清理历史遗留订阅记录
        const val RUANYIFENG_DIRECT_URL = "http://www.ruanyifeng.com/blog/atom.xml"
        // 已下线的备用镜像端点，仅用于清理历史遗留订阅记录
        const val RUANYIFENG_FALLBACK_URL = "https://yournote-apk.pages.dev/api/ruan-fallback"
        // Per-source and overall refresh ceilings. A stalled source must hold
        // the spinner only this long, then the refresh stops and reports it.
        const val PER_FEED_TIMEOUT_MS = 12_000L
        const val TOTAL_TIMEOUT_MS = 90_000L
        // How many subscribed feeds are fetched in parallel.
        const val FEED_CONCURRENCY = 4
    }

    private val db = AppDatabase.getDatabase(application)
    private val dao = db.noteDao()
    private val feedDao = db.feedDao()

    // One-shot event: id of a newly inserted note (first autosave of a
    // brand-new note). The add route consumes it to switch to edit/{id}, so
    // the editor save identity is never shared between the new-note page and
    // a real note.
    private val _savedNoteEvents = MutableSharedFlow<Int>(extraBufferCapacity = 8)
    val savedNoteEvents: SharedFlow<Int> = _savedNoteEvents

    // Home-screen tools (tasks, command palette, graph, stats, ask, RSS) used
    // to live in the three-dot menu, which grew into an unusable wall of
    // entries. They are now launched from Settings; the request travels back
    // here so the list screen (which owns their sheets) can open them after
    // the user returns from Settings. A buffered channel keeps the request
    // alive while the list screen is off-screen.
    private val toolRequests = Channel<String>(Channel.BUFFERED)
    val toolRequestEvents = toolRequests.receiveAsFlow()

    fun requestTool(name: String) {
        toolRequests.trySend(name)
    }

    private val _notes = dao.getActiveNotes()
        // A burst of writes (import, sync, batch tag edits) makes Room emit
        // several whole-table snapshots in a row; conflate keeps only the
        // newest one instead of decrypting each in turn.
        .conflate()
        .map { list -> decryptAll(list) }
        // Decrypting the whole table is real CPU work (AES-GCM + Base64 per
        // field). Without this it ran on viewModelScope's main dispatcher, so
        // every autosave froze the UI for the size of the notebook.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<Note>> = _notes

    /**
     * Every uuid stored locally, hidden chapters and trashed notes included.
     *
     * The cloud-only rows on the home screen compare against this instead of
     * [notes]: a chapter that lives in the database but not in the list is not
     * "not downloaded", it is just archived.
     */
    private val _localUuids = dao.getAllUuids()
        .conflate()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localUuids: StateFlow<List<String>> = _localUuids

    /**
     * Deep search over the whole live table, imported chapter notes included.
     *
     * [notes] only carries `hidden = 0` rows on purpose (the guide's 34 chapters
     * would flood the list), so a query whose only hits live inside a chapter
     * body came back empty -- that is the "can't search the guide" report. The
     * one-shot read below is the only search path allowed to see hidden rows;
     * it is debounced by the caller and decrypts on a worker thread, because
     * chapter bodies are ~1 MB together and AES-GCM per field is real work.
     */
    suspend fun searchAllNotes(query: String): List<Note> = withContext(Dispatchers.Default) {
        val q = query.trim()
        if (q.isEmpty()) {
            emptyList()
        } else {
            decryptAll(dao.getActiveNotesWithHiddenOnce())
                .filter {
                    it.title.contains(q, ignoreCase = true) ||
                        it.content.contains(q, ignoreCase = true)
                }
        }
    }

    private val _trashNotes = dao.getTrashNotes()
        .conflate()
        .map { list -> decryptAll(list) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashNotes: StateFlow<List<Note>> = _trashNotes

    private val _templates = dao.getTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val templates: StateFlow<List<TemplateEntity>> = _templates

    /** Subscribed feeds, for the Settings list. Subscribed only while the
     *  Settings/RSS screen is active; Eagerly opened the DB flow on every
     *  cold start even though the home list never reads it. */
    val feeds: StateFlow<List<Feed>> = feedDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            runCatching {
                // Permanently delete trash entries older than 30 days. Expiry is
                // a permanent delete like any other: without the cloud step the
                // file would come straight back as a "not downloaded" row.
                val cutoff = System.currentTimeMillis() - TRASH_RETENTION_MS
                deleteRemoteFor(application, dao.getTrashBefore(cutoff))
                dao.purgeTrash(cutoff)
            }
        }
        viewModelScope.launch {
            runCatching {
                // Remove image files no longer referenced by any note (covers
                // trash purge, deleted images, failed inserts, etc.).
                delay(2000)
                cleanupOrphanImages()
            }
        }
    }

    private var autoSaveJob: Job? = null
    private var currentNoteId: Int = 0
    private var currentNoteUuid: String? = null
    private val saveMutex = Mutex()

    init {
        // Seed the built-in template library on first launch.
        viewModelScope.launch {
            runCatching {
                if (dao.countTemplates() == 0) {
                    NoteTemplates.builtin().forEach { dao.insertTemplate(it) }
                }
            }
        }
        // Built-in relay columns: ensure the preset rows exist and carry the
        // current display name and canonical routing key. Deleting a row
        // removes it. A row created under an older internal key is repointed
        // here so it does not linger as a duplicate.
        viewModelScope.launch {
            val rows = feedDao.getAllOnce()
            suspend fun ensureRelay(title: String, url: String) {
                val existing = rows.firstOrNull { it.title == title }
                when {
                    existing == null -> feedDao.insert(Feed(url = url, title = title))
                    existing.url != url ->
                        feedDao.insert(existing.copy(url = url, title = title))
                }
            }
            ensureRelay(ShiyeFeed.TITLE, ShiyeFeed.URL)
            ensureRelay(WylFeed.TITLE, WylFeed.URL)
            // Third-party blog feed: the source site challenges direct clients,
            // so the preset row points at the Pages relay that re-fetches it.
            // A row seeded under the old direct/relay URL is repointed here so it
            // does not linger as a duplicate.
            ensureRelay(RUANYIFENG_TITLE, RUANYIFENG_FEED)
            // 旧直连地址与备用镜像已下线，清理历史遗留记录
            feedDao.deleteByUrl(RUANYIFENG_DIRECT_URL)
            feedDao.deleteByUrl(RUANYIFENG_FALLBACK_URL)
        }
        // Bootstrap the full life-guide (one note per chapter + a TOC note).
        // The 34 chapters ship inside the APK (content/ is merged into assets),
        // so a fresh, offline install gets them from local reads and a few
        // inserts instead of a 2.5 MB download. Once imported, a single
        // manifest request tells us whether upstream moved on, so the bundled
        // copy can still be refreshed without a full sync.
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            // Default on: the guide is the app's own content, so it should be
            // there on a fresh install without a manual "导入".
            if (ImportSources.isAutoImportEnabled(ctx)) {
                val src = ImportSources.load(ctx).firstOrNull { it.id == "guide-full" }
                if (src != null) {
                    // The guide ships in two editions: an English UI imports the
                    // English one. Each edition keeps its own import record, so
                    // switching the UI language later brings in the other
                    // edition instead of reporting "already imported".
                    val en = ImportSources.isEnglishUi(SettingsManager(ctx).language)
                    val key = if (en) src.id + "-en" else src.id
                    if (!ImportSources.hasImportedOnce(ctx, key)) {
                        runCatching { ImportSources.importMultiChapters(src, ctx, en = en) }
                    } else if (!en) {
                        runCatching { ImportSources.checkForUpdate(ctx, src.id) }
                    }
                    // Runs queued behind an in-flight import (same mutex), so it
                    // always judges the final table: keeps one note per title.
                    runCatching { ImportSources.dedupeGuideNotes(ctx) }
                }
            }
        }
        // One-time housekeeping for installations that imported the guide
        // before chapters were hidden: fold every chapter note behind its
        // table of contents so the note list shows a single entry.
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val prefs = ctx.getSharedPreferences("yournote_imports", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("guide_chapters_hidden", false)) {
                runCatching { ImportSources.hideImportedChapters(ctx) }
                prefs.edit().putBoolean("guide_chapters_hidden", true).apply()
            }
        }
    }

    // ---- Template CRUD ----

    suspend fun addTemplate(name: String, content: String) {
        val last = dao.getTemplates().first().lastOrNull()
        val nextOrder = (last?.sortOrder ?: -1) + 1
        dao.insertTemplate(TemplateEntity(name = name, content = content, sortOrder = nextOrder))
    }

    suspend fun updateTemplate(t: TemplateEntity) {
        dao.updateTemplate(t)
    }

    suspend fun deleteTemplate(id: Int) {
        dao.deleteTemplate(id)
    }

    fun setCurrentNoteId(id: Int) {
        currentNoteId = id
        if (id == 0) currentNoteUuid = null
    }

    fun setCurrentNote(note: Note) {
        currentNoteId = note.id
        currentNoteUuid = note.uuid
    }

    // One-shot hand-off between link resolution and the editor: resolving a
    // `[[link]]` already decrypts the target note, so the edit screen reuses
    // it instead of reading the same body from disk again a moment later.
    // Volatile because it is written on the IO thread and read on the UI one;
    // the 5 s window keeps a stale copy from being shown if the tap goes
    // nowhere.
    @Volatile private var prefetchedNote: Note? = null
    @Volatile private var prefetchedAt = 0L

    private fun rememberPrefetch(n: Note) {
        prefetchedNote = n
        prefetchedAt = System.currentTimeMillis()
    }

    suspend fun getNoteForEdit(id: Int): Note? {
        val cached = prefetchedNote
        if (cached != null && cached.id == id &&
            System.currentTimeMillis() - prefetchedAt < 5_000
        ) {
            prefetchedNote = null
            return ensureLocalImages(cached)
        }
        return withContext(Dispatchers.IO) {
            dao.getNoteById(id)?.let { decryptNote(it) }?.let { ensureLocalImages(it) }
        }
    }

    /**
     * Bulk refresh keeps feed pictures as remote `![](http…)` text to stay
     * fast. When the note is opened, pull any still-remote picture down to a
     * local (encrypted) image mark in the background, so the picture renders
     * offline instead of a missing-image stub. Idempotent: notes with no
     * remote URL are returned untouched; a URL that fails to load is dropped.
     */
    private suspend fun ensureLocalImages(note: Note): Note {
        val plain = note.content
        if (!plain.contains("![")) return note
        val upgraded = FeedImport.embedRemoteImages(plain) { url ->
            ImageStore.saveImageFromUrl(getApplication(), url)
        }
        if (upgraded == plain) return note
        val stored = note.copy(content = upgraded, updatedAt = System.currentTimeMillis())
        dao.updateNote(encryptNote(stored))
        return stored
    }

    // ─── E2EE helpers ──────────────────────────────────────────────────
    // Note.title/content are stored encrypted when E2EE is enabled; the VM is
    // the single boundary: everything above it (UI, search, LLM, widgets)
    // works on decrypted text, everything below it (DAO) receives ciphertext.

    private fun encryptNote(n: Note): Note = n.copy(
        title = E2eeManager.encryptText(n.title),
        content = E2eeManager.encryptText(n.content)
    )

    /**
     * Plaintext of every note seen so far, keyed by (id, updatedAt, unlocked).
     * Room re-emits the whole table after any write, and a save always bumps
     * `updatedAt`, so untouched notes hit the cache instead of paying another
     * AES-GCM round trip. Bounded to keep memory flat on big notebooks.
     */
    private val decryptCache = object : LinkedHashMap<String, Note>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Note>) =
            size > 800
    }
    // Id -> the one live key for that note. Every save mints a new version
    // key; without this the cache fills up with superseded copies of the same
    // note and starts evicting notes that are still in use.
    private val cacheKeyById = HashMap<Int, String>()
    private val decryptCacheLock = Any()

    private fun decryptNote(n: Note): Note {
        val key = "${n.id}:${n.updatedAt}:${E2eeManager.isUnlocked()}"
        synchronized(decryptCacheLock) { decryptCache[key]?.let { return it } }
        val out = n.copy(
            title = E2eeManager.decryptText(n.title),
            content = E2eeManager.decryptText(n.content)
        )
        synchronized(decryptCacheLock) {
            val previous = cacheKeyById.put(n.id, key)
            if (previous != null && previous != key) decryptCache.remove(previous)
            decryptCache[key] = out
        }
        return out
    }

    /**
     * Drops the cached plaintext for one note. Metadata-only edits (pin,
     * reminder, tags) do not bump `updatedAt`, so without this the cache keeps
     * returning the old object and the list never shows the change.
     */
    private fun invalidateCache(id: Int) {
        synchronized(decryptCacheLock) {
            cacheKeyById.remove(id)?.let { decryptCache.remove(it) }
        }
    }

    /**
     * Decrypts a whole snapshot, splitting the list across cores once it is
     * big enough to matter. Cold start used to walk a few hundred notes
     * serially; AES-GCM scales linearly with cores, so this is the cheapest
     * way to shorten the first screen on a phone with several big cores.
     */
    private val decryptChunks = (Runtime.getRuntime().availableProcessors() * 2)
        .coerceIn(1, 8)

    private suspend fun decryptAll(list: List<Note>): List<Note> {
        if (list.size <= 64 || decryptChunks == 1) return list.map { decryptNote(it) }
        return coroutineScope {
            list.chunked((list.size + decryptChunks - 1) / decryptChunks)
                .map { chunk -> async(Dispatchers.Default) { chunk.map { decryptNote(it) } } }
                .awaitAll()
                .flatten()
        }
    }

    private fun encryptVersion(v: NoteVersion): NoteVersion = v.copy(
        title = E2eeManager.encryptText(v.title),
        content = E2eeManager.encryptText(v.content)
    )

    private fun decryptVersion(v: NoteVersion): NoteVersion = v.copy(
        title = E2eeManager.decryptText(v.title),
        content = E2eeManager.decryptText(v.content)
    )

    /** Resolve a [[backlink]] target against the decrypted in-memory list
     *  (titles are encrypted at rest, so SQL title lookups are unavailable).
     *  Exact match first, then a case-insensitive, whitespace-trimmed
     *  fallback so hand-typed links and links from the backlinks panel
     *  resolve reliably. */
    suspend fun findNoteByTitle(title: String): Note? {
        val t = title.trim()
        val all = notes.value + trashNotes.value
        val hit = all.firstOrNull { it.title == t }
            ?: all.firstOrNull { it.title.trim().equals(t, ignoreCase = true) }
        if (hit != null) return hit.also { rememberPrefetch(it) }
        // Hidden notes (imported chapters) are filtered out of `notes`, so a
        // [[link]] would otherwise report "not found". Read titles only: the
        // chapter bodies add up to ~1 MB and pulling them all made every tap
        // stall for a noticeable moment.
        return withContext(Dispatchers.IO) {
            dao.getActiveTitleRows().firstOrNull { row ->
                runCatching { E2eeManager.decryptText(row.title) }.getOrNull()
                    ?.trim()?.equals(t, ignoreCase = true) == true
            }?.let { row -> dao.getNoteById(row.id)?.let { decryptNote(it) } }
        }?.also { rememberPrefetch(it) }
    }

    /** Daily-note helper: return the note titled [title] if it exists, otherwise
     *  create it (empty content) and return the new id. */
    suspend fun openOrCreateByTitle(title: String): Int? {
        findNoteByTitle(title)?.let { return it.id }
        val id = dao.insertNote(encryptNote(Note(title = title, content = "")))
        NoteWidgetProvider.notifyChanged(getApplication())
        return id.toInt()
    }

    // Manual add
    fun addNote(title: String, content: String) {
        viewModelScope.launch {
            dao.insertNote(encryptNote(Note(title = title, content = content)))
            NoteWidgetProvider.notifyChanged(getApplication())
        }
    }

    // Create a note from a template; returns the new note id for navigation.
    suspend fun createNoteFromTemplate(title: String, content: String): Int {
        val note = Note(title = title, content = content)
        val id = dao.insertNote(encryptNote(note)).toInt()
        currentNoteId = id
        currentNoteUuid = note.uuid
        NoteWidgetProvider.notifyChanged(getApplication())
        return id
    }

    /**
     * Add an RSS feed by URL; returns the feed title on success, null on failure.
     *
     * The fetch runs on [Dispatchers.IO]: callers invoke this from a composable
     * scope, which is the main thread, and a network call there throws
     * NetworkOnMainThreadException before the request is ever sent.
     */
    suspend fun addFeed(url: String): String? = addFeedResult(url).title

    /** Same as [addFeed] but keeps the failure reason so the UI can show it. */
    suspend fun addFeedResult(url: String): FeedAddResult = withContext(Dispatchers.IO) {
        try {
            val bearer = GitHubAuth.notesSession(getApplication())?.token
            val parsed = FeedFetcher.fetch(url, getApplication(), bearer)
            val normalized = FeedFetcher.normalizeUrl(url)
            // Re-subscribing the same address must not create a second feed —
            // and must not re-import the same articles.
            val existing = feedDao.findByUrl(normalized)
            val feed = existing ?: Feed(url = normalized, title = parsed.title)
            val feedId = if (existing != null) existing.id else feedDao.insert(feed)
            val stored = feed.copy(id = feedId, title = parsed.title)
            feedDao.touch(feedId, System.currentTimeMillis())
            // Import in the background. A feed can carry dozens of articles and
            // every article body image is downloaded and encrypted before the
            // note is stored, which used to keep the "added" message waiting for
            // tens of seconds. The subscription row is already committed, so the
            // list shows it at once and the notes stream in behind it.
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    FeedImport.importArticles(
                        dao, feedDao, stored, parsed.articles,
                        encrypt = { encryptNote(it) },
                        // Pictures in the article body are downloaded once and
                        // stored as local (encrypted) image marks, so the note
                        // renders them offline instead of showing a bare URL.
                        loadImage = { url -> ImageStore.saveImageFromUrl(getApplication(), url) }
                    )
                }.onSuccess {
                    feedDao.touch(feedId, System.currentTimeMillis())
                }
            }
            // added = -1: articles are still importing; the UI shows that state.
            FeedAddResult(parsed.title, null, -1, existing != null)
        } catch (e: FeedFetcher.FeedException) {
            FeedAddResult(null, e.message ?: "无法读取该订阅源")
        } catch (e: Exception) {
            FeedAddResult(null, "${e.javaClass.simpleName}: ${e.message ?: ""}".trim())
        }
    }

    /** Drops a subscription and its article ledger; imported notes stay. */
    suspend fun deleteFeed(feed: Feed) = withContext(Dispatchers.IO) {
        feedDao.deleteItems(feed.id)
        feedDao.delete(feed)
    }

    /**
     * Keep the built-in Gmail feed row aligned with the local on/off switch.
     * The relay holds the pre-seeded OAuth token; the app does no interactive
     * authorization. When the switch is off the preset row and its ledger are
     * removed so a refresh stops touching Gmail.
     */
    suspend fun setGmailEnabled(enabled: Boolean) =
        withContext(Dispatchers.IO) {
            val prefs = SettingsManager(getApplication())
            prefs.gmailEnabled = enabled
            val existing = feedDao.findByUrl(GmailFeed.URL)
            if (enabled) {
                if (existing == null) {
                    feedDao.insert(Feed(url = GmailFeed.URL, title = GmailFeed.TITLE))
                } else if (existing.title != GmailFeed.TITLE) {
                    feedDao.insert(existing.copy(title = GmailFeed.TITLE))
                }
            } else if (existing != null) {
                feedDao.deleteItems(existing.id)
                feedDao.delete(existing)
            }
        }

    /** Fetch every subscribed feed and add only articles not seen before. */
    suspend fun refreshAllFeeds(): FeedRefreshResult = coroutineScope {
        val feeds = feedDao.getAllOnce()
        val deadline = System.currentTimeMillis() + TOTAL_TIMEOUT_MS
        val pool = Semaphore(FEED_CONCURRENCY)
        val deferreds = feeds.map { f ->
            async(Dispatchers.IO) {
                pool.withPermit {
                    if (System.currentTimeMillis() >= deadline) return@async f to null
                    val outcome = withTimeoutOrNull(PER_FEED_TIMEOUT_MS) {
                        try {
                            val bearer = GitHubAuth.notesSession(getApplication())?.token
                            val parsed = FeedFetcher.fetch(f.url, getApplication(), bearer)
                            val n = FeedImport.importArticles(
                                dao, feedDao, f, parsed.articles,
                                encrypt = { encryptNote(it) },
                                // Bulk refresh: pictures are pulled on the next pass
                                // so a slow image host cannot hold the whole refresh.
                                embedImages = false,
                                loadImage = { url -> ImageStore.saveImageFromUrl(getApplication(), url) }
                            )
                            feedDao.touch(f.id, System.currentTimeMillis())
                            n
                        } catch (ce: kotlinx.coroutines.CancellationException) {
                            throw ce
                        } catch (e: Exception) {
                            DebugLog.log(
                                "feed",
                                "refresh failed ${f.title.ifBlank { f.url }}: ${e.message ?: e.javaClass.simpleName}"
                            )
                            -1 // source-level failure; counted below, refresh continues
                        }
                    }
                    f to outcome
                }
            }
        }
        var added = 0
        val failedTitles = mutableListOf<String>()
        var timedOut = false
        deferreds.forEach { d ->
            val (f, outcome) = d.await()
            when {
                outcome == null -> {
                    if (System.currentTimeMillis() >= deadline) timedOut = true
                    failedTitles += f.title.ifBlank { f.url }
                }
                outcome < 0 -> failedTitles += f.title.ifBlank { f.url }
                else -> added += outcome
            }
        }
        FeedRefreshResult(added, failedTitles.size, timedOut, failedTitles)
    }

    /** One queued editor state, kept verbatim (whitespace included). */
    private data class PendingSave(
        val title: String,
        val content: String,
        val indents: String,
        val tags: String?
    )

    @Volatile
    private var pendingSave: PendingSave? = null

    fun autoSaveNote(
        title: String,
        content: String,
        indents: String = "",
        tags: String? = null
    ) {
        // Tags are metadata only. The body is stored exactly as typed — a `#`
        // in prose is text, never a tag — and the `tags` column comes from the
        // tag dialog / auto-tag action, carried in by the editor.
        val queued = PendingSave(title, content, indents, tags)
        pendingSave = queued
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(500)
            writePendingSave(queued)
        }
    }

    /**
     * Writes the last queued edit right now instead of waiting out the 500 ms
     * debounce. The editor calls this from its back handler: typing a space and
     * immediately leaving used to lose that keystroke because the pending save
     * was still sitting in the debounce window.
     */
    fun flushPendingSave() {
        val queued = pendingSave ?: return
        pendingSave = null
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch { writePendingSave(queued) }
    }

    private suspend fun writePendingSave(queued: PendingSave) {
        val title = queued.title
        val content = queued.content
        val indents = queued.indents
        val tags = queued.tags
        if (title.isNotBlank() || content.isNotBlank()) {
                withContext(NonCancellable) {
                    saveMutex.withLock {
                        val timestamp = System.currentTimeMillis()
                        val uuid = currentNoteUuid
                        if (uuid == null) {
                            // First save of a new note: insert once and remember its identity.
                            val note = Note(title = title, content = content, timestamp = timestamp, indents = indents, tags = tags.orEmpty())
                            val newId = dao.insertNote(encryptNote(note))
                            currentNoteId = newId.toInt()
                            currentNoteUuid = note.uuid
                            _savedNoteEvents.tryEmit(newId.toInt())
                        } else {
                            val existing = dao.getActiveNoteByUuid(uuid)
                            if (existing != null) {
                                // Snapshot the state *before* this save so the
                                // history shows what the note looked like.
                                snapshotBeforeSave(
                                    existing.id,
                                    E2eeManager.decryptText(existing.title),
                                    E2eeManager.decryptText(existing.content),
                                    existing.indents
                                )
                                // Update the same note instead of creating a duplicate.
                                // The editor always posts the current tag list, so an
                                // explicit tag edit survives; a null list means "no
                                // change" and keeps whatever the column already holds.
                                dao.updateNote(encryptNote(existing.copy(
                                    title = title,
                                    content = content,
                                    timestamp = timestamp,
                                    updatedAt = timestamp,
                                    indents = indents,
                                    tags = tags ?: existing.tags
                                )))
                            } else {
                                // The note was deleted while editing: start a fresh one.
                                val note = Note(title = title, content = content, timestamp = timestamp, indents = indents, tags = tags.orEmpty())
                                val newId = dao.insertNote(encryptNote(note))
                                currentNoteId = newId.toInt()
                                currentNoteUuid = note.uuid
                                _savedNoteEvents.tryEmit(newId.toInt())
                            }
                        }
                    }
                }
            }
        NoteWidgetProvider.notifyChanged(getApplication())
    }

    /** Replaces the tags column of an existing note. Used by the manual tag
     *  dialog so a tag change lands immediately (and so removing every tag can
     *  actually clear the column, which auto-save deliberately never does). */
    fun setNoteTags(noteId: Int, tags: String) {
        if (noteId <= 0) return
        viewModelScope.launch {
            saveMutex.withLock {
                val existing = withContext(Dispatchers.IO) { dao.getNoteById(noteId) } ?: return@launch
                dao.updateNote(existing.copy(tags = tags))
                invalidateCache(noteId)
                NoteWidgetProvider.notifyChanged(getApplication())
            }
        }
    }

    fun updateNote(id: Int, title: String, content: String, indents: String = "") {
        viewModelScope.launch {
            // Hidden notes (imported chapters) are not in `notes`, so fall back
            // to a direct lookup — otherwise edits inside them are dropped.
            val existing = notes.value.find { it.id == id }
                ?: withContext(Dispatchers.IO) { dao.getNoteById(id) }?.let { decryptNote(it) }
            if (existing != null) {
                val now = System.currentTimeMillis()
                dao.updateNote(encryptNote(existing.copy(
                    title = title,
                    content = content,
                    timestamp = now,
                    updatedAt = now,
                    indents = indents
                )))
                NoteWidgetProvider.notifyChanged(getApplication())
            }
        }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch {
            dao.softDeleteNote(note.id, System.currentTimeMillis())
            val seedTitle = E2eeManager.decryptText(note.title)
            if (SeedNotes.isSeedTitle(seedTitle)) SeedNotes.markDeleted(getApplication(), seedTitle)
            NoteWidgetProvider.notifyChanged(getApplication())
        }
    }

    fun restoreNote(note: Note) {
        viewModelScope.launch {
            dao.restoreNoteAndTouch(note.id, System.currentTimeMillis())
            val seedTitle = E2eeManager.decryptText(note.title)
            if (SeedNotes.isSeedTitle(seedTitle)) SeedNotes.markRestored(getApplication(), seedTitle)
            NoteWidgetProvider.notifyChanged(getApplication())
        }
    }

    /** Pin (or unpin) a note; pinned notes sort to the top of the list. */
    fun setPinned(note: Note, pinned: Boolean) {
        viewModelScope.launch {
            dao.setPinned(note.id, pinned)
            invalidateCache(note.id)
            NoteWidgetProvider.notifyChanged(getApplication())
        }
    }

    /** Set / clear a note reminder; the alarm is scheduled by ReminderScheduler
     *  (caller side), this only persists the timestamp. */
    fun setReminder(noteId: Int, reminderAt: Long?) {
        viewModelScope.launch {
            dao.setReminder(noteId, reminderAt)
            invalidateCache(noteId)
        }
    }

    /**
     * Repository paths that belong to [note]: the name the slug produces today
     * plus any older name the index still remembers, because renaming a note
     * moves its file and the title-derived slug is not stable.
     */
    private fun remotePathsFor(note: Note, index: Map<String, String>): List<String> {
        val stem = note.uuid.replace("-", "").take(8)
        val byUuid = index.keys.filter { SyncIndex.uuidOf(it) == stem }
        return (byUuid + GitHubNotes.pathFor(note)).distinct()
    }

    /**
     * Remove [notes]' files from the mirror.
     *
     * A delete that only clears the local row is not permanent: the file is
     * still in the repository, so the next sync lists it again as
     * "not downloaded" and a tap brings it back. Everything therefore goes
     * through here first. When that cannot run — no session, or no network —
     * the paths are parked in [PendingCloudDeletes] and retried by the next
     * successful sync instead of silently coming back.
     */
    private suspend fun deleteRemoteFor(context: Context, notes: List<Note>) {
        if (notes.isEmpty()) return
        val index = SyncIndex.load(context)
        val paths = notes.flatMap { remotePathsFor(it, index) }.distinct()
        if (paths.isEmpty()) return
        val session = GitHubAuth.notesSession(context)
        if (session == null) {
            // Never uploaded from this device: nothing to remove, and leaving
            // paths queued would delete files a later account does not own.
            return
        }
        val ok = runCatching {
            GitHubNotes.deleteRemote(session.token, session.login, paths)
        }.getOrElse {
            DebugLog.log("dl", "trash-purge failed: ${it.javaClass.simpleName}")
            false
        }
        if (ok) {
            SyncIndex.removePaths(context, paths.toSet())
            PendingCloudDeletes.remove(context, paths)
            DebugLog.log("dl", "trash-purge remote=${paths.size}")
        } else {
            PendingCloudDeletes.add(context, paths)
            DebugLog.log("dl", "trash-purge queued=${paths.size}")
        }
    }

    fun deleteForever(note: Note) {
        viewModelScope.launch {
            deleteRemoteFor(getApplication(), listOf(note))
            dao.deleteForever(note.id)
            dao.deleteVersionsForNote(note.id)
            feedDao.deleteItemsForNote(note.id)
            cleanupOrphanImages()
            NoteWidgetProvider.notifyChanged(getApplication())
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            // One commit for the whole pile: emptying forty chapters through
            // forty separate commits would take minutes and trip rate limits.
            deleteRemoteFor(getApplication(), trashNotes.value)
            val trashedIds = trashNotes.value.map { it.id }
            dao.emptyTrash()
            trashedIds.forEach { feedDao.deleteItemsForNote(it) }
            cleanupOrphanImages()
            NoteWidgetProvider.notifyChanged(getApplication())
        }
    }

    fun clearAllNotes() {
        viewModelScope.launch {
            deleteRemoteFor(getApplication(), dao.getAllNotesRaw())
            val ids = dao.getAllNotesRaw().map { it.id }
            notes.value.forEach { dao.deleteNote(it) }
            ids.forEach { feedDao.deleteItemsForNote(it) }
            currentNoteId = 0
            currentNoteUuid = null
            cleanupOrphanImages()
            NoteWidgetProvider.notifyChanged(getApplication())
        }
    }

    fun getNoteById(id: Int): Note? {
        return notes.value.find { it.id == id }
    }

    /** Deletes image/audio files under files/images & files/audio that no
     *  note references (voice notes included). */
    private fun cleanupOrphanImages() {
        try {
            val referenced = mutableSetOf<String>()
            (notes.value + trashNotes.value).forEach { note ->
                referenced.addAll(ImageStore.extractImageNames(note.content))
                referenced.addAll(AudioStore.extractAudioNames(note.content))
            }
            ImageStore.imagesDir(getApplication()).listFiles()?.forEach { f ->
                if (f.name !in referenced) f.delete()
            }
            AudioStore.audioDir(getApplication()).listFiles()?.forEach { f ->
                if (f.name !in referenced) f.delete()
            }
        } catch (e: Exception) {
            // Never let cleanup break normal app flow.
        }
    }

    // --- Import / Export Logic (Encrypted) ---

    fun exportNotesToJson(password: String): String {
        val notesList = notes.value
        val jsonArray = JSONArray()
        for (note in notesList) {
            val obj = JSONObject()
            obj.put("uuid", note.uuid)
            obj.put("title", note.title)
            obj.put("content", note.content)
            obj.put("timestamp", note.timestamp)
            obj.put("pinned", note.pinned)
            obj.put("indents", note.indents)
            jsonArray.put(obj)
        }
        val jsonString = jsonArray.toString()
        return EncryptionUtils.encrypt(jsonString, password)
    }

    /**
     * Restores notes from an encrypted backup file.
     * Returns true only when the payload decrypts successfully AND parses as a valid
     * JSON array of notes. Corrupted or non-backup content returns false.
     */
    suspend fun importNotesFromJson(encryptedJson: String, password: String): Boolean {
        val json = EncryptionUtils.decrypt(encryptedJson, password)
            ?: runCatching { EncryptionUtils.decryptLegacy(encryptedJson) }.getOrNull()
        if (json == null) return false
        return try {
            val jsonArray = JSONArray(json)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val uuid = obj.optString("uuid")
                if (uuid.isEmpty()) continue

                val title = obj.optString("title")
                val content = obj.optString("content")
                val timestamp = obj.optLong("timestamp")
                val pinned = obj.optBoolean("pinned", false)
                val indents = obj.optString("indents", "")

                val importedNote = Note(
                    uuid = uuid,
                    title = title,
                    content = content,
                    timestamp = timestamp,
                    pinned = pinned,
                    indents = indents
                )
                upsertSyncedNote(importedNote)
            }
            true
        } catch (e: Exception) {
            Log.e("NotesViewModel", "Import note failed", e)
            false
        }
    }

    // ─── E2EE migration ────────────────────────────────────────────────
    // Enabling E2EE re-encrypts every existing plaintext row (notes +
    // version snapshots) in place; disabling decrypts them back. Both only
    // touch fields that are not already encrypted.

    suspend fun migrateToEncrypted() {
        dao.getAllNotesRaw().forEach { n ->
            val t = if (E2eeManager.isEncrypted(n.title)) n.title else E2eeManager.encryptText(n.title)
            val c = if (E2eeManager.isEncrypted(n.content)) n.content else E2eeManager.encryptText(n.content)
            if (t != n.title || c != n.content) {
                dao.updateNote(n.copy(title = t, content = c))
            }
        }
        dao.getAllVersionsRaw().forEach { v ->
            val t = if (E2eeManager.isEncrypted(v.title)) v.title else E2eeManager.encryptText(v.title)
            val c = if (E2eeManager.isEncrypted(v.content)) v.content else E2eeManager.encryptText(v.content)
            if (t != v.title || c != v.content) {
                dao.insertVersion(v.copy(title = t, content = c))
            }
        }
    }

    suspend fun decryptAll() {
        dao.getAllNotesRaw().forEach { n ->
            val t = E2eeManager.decryptText(n.title)
            val c = E2eeManager.decryptText(n.content)
            if (t != n.title || c != n.content) {
                dao.updateNote(n.copy(title = t, content = c))
            }
        }
        dao.getAllVersionsRaw().forEach { v ->
            val t = E2eeManager.decryptText(v.title)
            val c = E2eeManager.decryptText(v.content)
            if (t != v.title || c != v.content) {
                dao.insertVersion(v.copy(title = t, content = c))
            }
        }
    }

    private suspend fun upsertSyncedNote(syncedNote: Note) {
        val existing = dao.getActiveNoteByUuid(syncedNote.uuid)
        val enc = encryptNote(syncedNote)
        if (existing != null) {
            if (syncedNote.timestamp > existing.timestamp) {
                // Keep the local visibility flag: a cloud-synced payload of a
                // hidden imported chapter must not resurface it in the list.
                dao.updateNote(enc.copy(id = existing.id, hidden = existing.hidden))
            }
        } else {
            dao.insertNote(enc.copy(id = 0))
        }
    }

    // ─── Version history (OneNote-style) ─────────────────────────────────

    /**
     * Records the state that is about to be overwritten. Consecutive saves
     * within [VERSION_MERGE_MS] collapse into the latest snapshot instead of
     * growing a per-keystroke list; identical content is skipped entirely.
     */
    private suspend fun snapshotBeforeSave(noteId: Int, title: String, content: String, indents: String) {
        val latest = dao.getVersions(noteId).firstOrNull()
        if (latest != null &&
            E2eeManager.decryptText(latest.title) == title &&
            E2eeManager.decryptText(latest.content) == content
        ) return
        val now = System.currentTimeMillis()
        val encTitle = E2eeManager.encryptText(title)
        val encContent = E2eeManager.encryptText(content)
        if (latest != null && now - latest.createdAt < VERSION_MERGE_MS) {
            // Merge into the newest snapshot (same id → replace).
            dao.insertVersion(latest.copy(
                title = encTitle, content = encContent, indents = indents, createdAt = now
            ))
        } else {
            dao.insertVersion(NoteVersion(
                noteId = noteId, title = encTitle, content = encContent, indents = indents
            ))
        }
        dao.trimVersions(noteId, NoteVersion.MAX_PER_NOTE)
    }

    /** Newest-first snapshot list for the history sheet. */
    suspend fun getVersions(noteId: Int): List<NoteVersion> =
        dao.getVersions(noteId).map { decryptVersion(it) }

    /**
     * Restores a snapshot into the note (title/content/indents). Returns the
     * restored note so the caller can refresh editor state.
     */
    suspend fun restoreVersion(version: NoteVersion): Note? {
        val existing = dao.getNoteById(version.noteId) ?: return null
        val restored = existing.copy(
            title = version.title,
            content = version.content,
            indents = version.indents,
            timestamp = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        dao.updateNote(encryptNote(restored))
        NoteWidgetProvider.notifyChanged(getApplication())
        return decryptNote(restored)
    }

    /**
     * Checkpoint created when leaving the editor: if the current state differs
     * from the latest snapshot, force a new version (no merge window) so every
     * editing session is captured as one history entry.
     */
    fun finalizeVersion(noteId: Int, title: String, content: String, indents: String) {
        viewModelScope.launch {
            if (noteId <= 0) return@launch
            val latest = dao.getVersions(noteId).firstOrNull()
            if (latest != null &&
                E2eeManager.decryptText(latest.title) == title &&
                E2eeManager.decryptText(latest.content) == content
            ) return@launch
            dao.insertVersion(NoteVersion(
                noteId = noteId,
                title = E2eeManager.encryptText(title),
                content = E2eeManager.encryptText(content),
                indents = indents
            ))
            dao.trimVersions(noteId, NoteVersion.MAX_PER_NOTE)
        }
    }
}
