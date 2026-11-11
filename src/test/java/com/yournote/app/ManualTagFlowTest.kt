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
 * Reproduces the "manually added tag never shows up" report end to end:
 * editor appends a `#tag` line to the content, autosave must persist it into
 * the dedicated `tags` column, and the note card must read it back.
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
    fun `manual tag line is persisted into the tags column and read back`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = NotesViewModel(app)

        // What the editor produces after the user adds two tags via the dialog.
        val editorContent = "正文第一行\n\n#工作 #灵感"
        vm.autoSaveNote("标签测试", editorContent, "")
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
        assertTrue("tag lines must leave the body", !saved.content.contains("#工作"))

        // The home card reads tags through noteTags(note).
        assertEquals(listOf("工作", "灵感"), noteTags(saved))
    }
}
