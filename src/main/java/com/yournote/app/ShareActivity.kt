package com.yournote.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Send to yournote" capture entry (OneNote Clipper style).
 *
 * Other apps share text / links / images (or several images at once) into
 * this activity; it saves them as a brand-new note and returns to the sender.
 * The note's content is assembled from the shared text plus `[img:...]` marks
 * for every image, copied into the app-private images folder right away
 * (the granted read permission on a shared content:// URI only lasts for the
 * lifetime of this intent). No UI is shown.
 */
class ShareActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val strings = resolveStrings(SettingsManager(this).language)
        handleIntent(intent, strings)
    }

    private fun handleIntent(intent: Intent, strings: Strings) {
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
        if (text.isNullOrBlank() && streams.isEmpty()) {
            finish()
            return
        }

        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                // Copy every image into app-private storage while the granted
                // read permission is still alive, then assemble the note body.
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
                val dao = AppDatabase.getDatabase(this@ShareActivity).noteDao()
                // E2EE: while locked the data key is not in memory, so writing
                // would silently store plaintext — refuse instead.
                if (E2eeManager.isLocked(this@ShareActivity)) {
                    return@withContext false
                }
                val note = Note(title = title, content = body.toString())
                dao.insertNote(note.copy(
                    title = E2eeManager.encryptText(note.title),
                    content = E2eeManager.encryptText(note.content)
                ))
                true
            }
            if (saved) {
                Toast.makeText(this@ShareActivity, strings.sharedSaved, Toast.LENGTH_SHORT).show()
            }
            finish()
        }
    }
}
