package com.yournote.app

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import kotlinx.coroutines.runBlocking

/**
 * Tags added through the tag dialog must survive autosave in the dedicated
 * `tags` column, while the body keeps every `#` the user typed as plain text.
 *
 * Autosave runs on viewModelScope (Main dispatcher) with a 500 ms debounce, so
 * the test drives the Robolectric main looper instead of blocking it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ManualTagFlowTest {

    private fun idle(ms: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    @Test
    fun `manual tags persist in the column while the body keeps its hashes`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        // The launch bootstrap would download the guide into this test DB.
        ImportSources.setAutoImportEnabled(app, false)
        val vm = NotesViewModel(app)

        // What the editor posts after the user added two tags via the dialog:
        // body untouched (a `#` in prose stays text), tags in their own column.
        val editorContent = "正文第一行，提到 C# 和 #1 问题"
        vm.autoSaveNote("标签测试", editorContent, "", "工作 灵感")
        idle(2000)

        val dao = AppDatabase.getDatabase(app).noteDao()
        // Autosave is delay(500) on the main dispatcher, then a Room write on a
        // worker thread. Advancing the virtual clock alone returns before that
        // worker finishes, so on a loaded CI box the row is simply not there
        // yet and the assertion loses the race. Poll instead, with a ceiling
        // that still fails loudly if autosave is genuinely broken.
        var saved: Note? = null
        val deadline = System.currentTimeMillis() + 8_000
        while (System.currentTimeMillis() < deadline) {
            idle(100)
            Thread.sleep(5)
            saved = runBlocking { dao.getActiveNotesOnce() }.firstOrNull { it.title == "标签测试" }
            if (saved != null) break
        }
        assertTrue("note should have been saved", saved != null)
        assertEquals("tags column", "工作 灵感", saved!!.tags)
        assertTrue("body hash must stay text", saved.content.contains("C# 和 #1"))

        // The home card reads tags through noteTags(note).
        assertEquals(listOf("工作", "灵感"), noteTags(saved))
    }
}
