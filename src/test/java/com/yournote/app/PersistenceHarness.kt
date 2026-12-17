package com.yournote.app

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.robolectric.Shadows.shadowOf

/**
 * Shared harness for end-to-end persistence tests: real Room database + the
 * real NotesViewModel, driven on Robolectric's main looper.
 *
 * Two things make naive tests lie here, so both are handled explicitly:
 *
 *  1. `notes`/`trashNotes`/`templates` are `WhileSubscribed`, so without a
 *     subscriber their `value` stays empty forever. We keep collectors alive
 *     for the duration of the test.
 *  2. The save chain is `viewModelScope.launch { delay(500); dao... }` on the
 *     main dispatcher. Blocking the test thread (runBlocking) would deadlock
 *     it, and only pumping the looper without draining the IO result gives a
 *     false pass. So assertions go through [onDatabase] (query on a worker
 *     thread while the main looper keeps draining) or [await] (poll an
 *     in-memory value) — never a bare runBlocking on the test thread.
 */
open class PersistenceHarness {

    protected lateinit var app: Application
    protected lateinit var dao: NoteDao
    protected lateinit var vm: NotesViewModel
    private val collectors = mutableListOf<Thread>()

    @Before
    fun harnessSetUp() {
        app = ApplicationProvider.getApplicationContext()
        // Keep the guide import out of the test database: it downloads the
        // bundled chapters, slows every test and adds noise to list assertions. This
        // must be the switch the app actually reads — the old
        // `guide_user_removed` flag no longer gates the bootstrap.
        ImportSources.setAutoImportEnabled(app, false)
        dao = AppDatabase.getDatabase(app).noteDao()
        vm = NotesViewModel(app)
        collectors += collectInBackground { vm.notes.collect { } }
        collectors += collectInBackground { vm.trashNotes.collect { } }
        collectors += collectInBackground { vm.templates.collect { } }
        pump(600)
    }

    @After
    fun harnessTearDown() {
        collectors.forEach { runCatching { it.interrupt() } }
        collectors.clear()
    }

    private fun collectInBackground(block: suspend () -> Unit): Thread =
        Thread {
            runCatching { runBlocking { block() } }
        }.also { it.isDaemon = true; it.start() }

    /** Advance the main looper's clock and let queued main-thread work run. */
    protected fun pump(ms: Long = 2000) {
        val looper = Looper.getMainLooper()
        var left = ms
        while (left > 0) {
            shadowOf(looper).idleFor(Duration.ofMillis(100))
            Thread.sleep(5)
            left -= 100
        }
    }

    /** Poll an in-memory condition while draining the looper; false on timeout. */
    protected fun await(timeoutMs: Long = 8_000, cond: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            Thread.sleep(5)
            if (runCatching(cond).getOrDefault(false)) return true
        }
        return runCatching(cond).getOrDefault(false)
    }

    /** Run a database query on a worker thread while the main looper drains. */
    protected fun <T> onDatabase(block: suspend () -> T): T {
        var out: Any? = null
        var failure: Throwable? = null
        val worker = Thread {
            try {
                out = runBlocking { block() }
            } catch (e: Throwable) {
                failure = e
            }
        }
        worker.start()
        val deadline = System.currentTimeMillis() + 10_000
        while (worker.isAlive && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
        worker.join(2_000)
        failure?.let { throw it }
        @Suppress("UNCHECKED_CAST")
        return out as T
    }

    /** Seed a note straight through the DAO (bypasses the editor). */
    protected fun seedNote(
        title: String,
        content: String = "正文",
        pinned: Boolean = false,
        hidden: Boolean = false,
        tags: String = ""
    ): Int = onDatabase {
        dao.insertNote(Note(title = title, content = content, pinned = pinned, hidden = hidden, tags = tags))
    }.toInt()

    protected fun unique(prefix: String) = "$prefix-${System.nanoTime()}"

    protected fun requireVisible(title: String) {
        pump(1500)
        assertTrue("expected note in list: $title", vm.notes.value.any { it.title == title })
    }
}
