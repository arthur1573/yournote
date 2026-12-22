package com.yournote.app

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Send to yournote" capture entry (OneNote / Evernote Clipper style).
 *
 * Other apps share text / links / images into this activity. Text shares show
 * a mode picker: new note (default), append to today's daily note, or save as
 * a bookmark. Image shares (no text) are saved straight away as a new note.
 * The note content is assembled from the shared text plus `[img:...]` marks
 * for every image, copied into the app-private images folder right away
 * (the granted read permission on a shared content:// URI only lasts for the
 * lifetime of this intent).
 */
class ShareActivity : ComponentActivity() {

    private lateinit var strings: Strings
    private var pendingText: String? = null
    private val pendingStreams = mutableListOf<Uri>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        strings = resolveStrings(SettingsManager(this).language)

        val action = intent.action
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
        val streams = mutableListOf<Uri>()
        when (action) {
            Intent.ACTION_SEND -> {
                intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { streams.add(it) }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
                    ?.let { streams.addAll(it) }
            }
        }
        pendingText = text
        pendingStreams.addAll(streams)

        if (text.isNullOrBlank() && streams.isEmpty()) {
            finish()
            return
        }

        if (!text.isNullOrBlank()) {
            // Text share: ask the user which mode to use (Evernote Clipper style).
            showModePicker(text)
        } else {
            // Image-only share: save straight away.
            lifecycleScope.launch {
                if (saveNewNote(null, streams)) {
                    Toast.makeText(this@ShareActivity, strings.sharedSaved, Toast.LENGTH_SHORT).show()
                }
                finish()
            }
        }
    }

    private fun showModePicker(text: String) {
        val options = arrayOf(strings.shareNewNote, strings.shareAppendDaily, strings.shareBookmark)
        AlertDialog.Builder(this)
            .setTitle(strings.shareModeTitle)
            .setItems(options) { _, which ->
                lifecycleScope.launch {
                    val ok = when (which) {
                        0 -> saveNewNote(text, pendingStreams)
                        1 -> appendToDaily(text)
                        else -> saveBookmark(text)
                    }
                    if (ok) toastSaved(which)
                    finish()
                }
            }
            .setNegativeButton(strings.shareCancel) { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    /** Save as a brand-new note (existing behavior). */
    private suspend fun saveNewNote(text: String?, streams: List<Uri>): Boolean =
        runCatching {
            withContext(Dispatchers.IO) {
                val imageNames = mutableListOf<String>()
                for (uri in streams) {
                    ImageStore.saveImage(this@ShareActivity, uri)?.let { imageNames.add(it) }
                }
                val body = StringBuilder()
                if (!text.isNullOrBlank()) body.append(text)
                if (body.isNotBlank() && imageNames.isNotEmpty()) body.append("\n\n")
                for (name in imageNames) body.append("[img:$name]")
                if (body.isBlank()) return@withContext false

                val title = if (text.isNullOrBlank()) {
                    strings.imageNoteTitle
                } else {
                    text.lineSequence().first().take(30)
                }
                insertEncrypted(Note(title = title, content = body.toString()))
            }
        }.getOrDefault(false)

    /** Append to today's daily note (created on demand), Evernote Clipper style. */
    private suspend fun appendToDaily(text: String): Boolean =
        runCatching {
            withContext(Dispatchers.IO) {
                if (E2eeManager.isLocked(this@ShareActivity)) return@withContext false
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                val dao = AppDatabase.getDatabase(this@ShareActivity).noteDao()
                val existing = dao.getActiveNoteByTitle(today)
                if (existing != null) {
                    // E2EE: stored content may be ciphertext — decrypt, append, re-encrypt.
                    val plain = E2eeManager.decryptText(existing.content)
                    val merged = plain.trimEnd() + "\n\n" + text
                    dao.updateNote(
                        existing.copy(
                            content = E2eeManager.encryptText(merged),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                } else {
                    val now = System.currentTimeMillis()
                    dao.insertNote(
                        Note(
                            title = today,
                            content = E2eeManager.encryptText(text),
                            timestamp = now,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                }
                true
            }
        }.getOrDefault(false)

    /** Save as a bookmark-style note: title prefixed with a bookmark mark. */
    private suspend fun saveBookmark(text: String): Boolean =
        runCatching {
            withContext(Dispatchers.IO) {
                val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: text
                insertEncrypted(Note(title = "🔖 ${firstLine.take(28)}", content = text))
            }
        }.getOrDefault(false)

    /** Insert a note through the E2EE layer (refuses while locked). */
    private suspend fun insertEncrypted(note: Note): Boolean =
        runCatching {
            withContext(Dispatchers.IO) {
                if (E2eeManager.isLocked(this@ShareActivity)) return@withContext false
                val dao = AppDatabase.getDatabase(this@ShareActivity).noteDao()
                dao.insertNote(
                    note.copy(
                        title = E2eeManager.encryptText(note.title),
                        content = E2eeManager.encryptText(note.content)
                    )
                )
                true
            }
        }.getOrDefault(false)

    private fun toastSaved(mode: Int) {
        val msg = when (mode) {
            1 -> strings.shareAppendedToast
            2 -> strings.shareBookmarkToast
            else -> strings.sharedSaved
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
