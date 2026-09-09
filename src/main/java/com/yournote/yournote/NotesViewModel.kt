package com.yournote.yournote

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class NotesViewModel(application: Application) : AndroidViewModel(application) {

    private companion object {
        const val TRASH_RETENTION_MS = 30L * 24 * 60 * 60 * 1000
    }

    private val db = AppDatabase.getDatabase(application)
    private val dao = db.noteDao()

    private val _notes = dao.getActiveNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<Note>> = _notes

    private val _trashNotes = dao.getTrashNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashNotes: StateFlow<List<Note>> = _trashNotes

    init {
        viewModelScope.launch {
            // Permanently delete trash entries older than 30 days.
            val cutoff = System.currentTimeMillis() - TRASH_RETENTION_MS
            dao.purgeTrash(cutoff)
        }
    }

    private var autoSaveJob: Job? = null
    private var currentNoteId: Int = 0
    private var currentNoteUuid: String? = null
    private val saveMutex = Mutex()

    fun setCurrentNoteId(id: Int) {
        currentNoteId = id
        if (id == 0) currentNoteUuid = null
    }

    fun setCurrentNote(note: Note) {
        currentNoteId = note.id
        currentNoteUuid = note.uuid
    }

    suspend fun getNoteForEdit(id: Int): Note? = dao.getNoteById(id)

    // Manual add
    fun addNote(title: String, content: String) {
        viewModelScope.launch {
            dao.insertNote(Note(title = title, content = content))
        }
    }

    fun autoSaveNote(title: String, content: String) {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(500)
            if (title.isNotBlank() || content.isNotBlank()) {
                withContext(NonCancellable) {
                    saveMutex.withLock {
                        val timestamp = System.currentTimeMillis()
                        val uuid = currentNoteUuid
                        if (uuid == null) {
                            // First save of a new note: insert once and remember its identity.
                            val note = Note(title = title, content = content, timestamp = timestamp)
                            val newId = dao.insertNote(note)
                            currentNoteId = newId.toInt()
                            currentNoteUuid = note.uuid
                        } else {
                            val existing = dao.getActiveNoteByUuid(uuid)
                            if (existing != null) {
                                // Update the same note instead of creating a duplicate.
                                dao.updateNote(existing.copy(title = title, content = content, timestamp = timestamp))
                            } else {
                                // The note was deleted while editing: start a fresh one.
                                val note = Note(title = title, content = content, timestamp = timestamp)
                                val newId = dao.insertNote(note)
                                currentNoteId = newId.toInt()
                                currentNoteUuid = note.uuid
                            }
                        }
                    }
                }
            }
        }
    }

    fun updateNote(id: Int, title: String, content: String) {
        viewModelScope.launch {
            val existing = notes.value.find { it.id == id }
            if (existing != null) {
                dao.updateNote(existing.copy(title = title, content = content, timestamp = System.currentTimeMillis()))
            }
        }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch {
            dao.softDeleteNote(note.id, System.currentTimeMillis())
        }
    }

    fun restoreNote(note: Note) {
        viewModelScope.launch {
            dao.restoreNote(note.id)
        }
    }

    fun deleteForever(note: Note) {
        viewModelScope.launch {
            dao.deleteForever(note.id)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            dao.emptyTrash()
        }
    }

    fun clearAllNotes() {
        viewModelScope.launch {
            notes.value.forEach { dao.deleteNote(it) }
            currentNoteId = 0
            currentNoteUuid = null
        }
    }

    fun getNoteById(id: Int): Note? {
        return notes.value.find { it.id == id }
    }

    // --- Import / Export Logic (Encrypted) ---

    fun exportNotesToJson(): String {
        val notesList = notes.value
        val jsonArray = JSONArray()
        for (note in notesList) {
            val obj = JSONObject()
            obj.put("uuid", note.uuid)
            obj.put("title", note.title)
            obj.put("content", note.content)
            obj.put("timestamp", note.timestamp)
            jsonArray.put(obj)
        }
        val jsonString = jsonArray.toString()
        return EncryptionUtils.encrypt(jsonString)
    }

    /**
     * Restores notes from an encrypted backup file.
     * Returns true only when the payload decrypts successfully AND parses as a valid
     * JSON array of notes. Corrupted or non-backup content returns false.
     */
    suspend fun importNotesFromJson(encryptedJson: String): Boolean {
        return try {
            val json = EncryptionUtils.decrypt(encryptedJson)
            val jsonArray = JSONArray(json)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val uuid = obj.optString("uuid")
                if (uuid.isEmpty()) continue

                val title = obj.optString("title")
                val content = obj.optString("content")
                val timestamp = obj.optLong("timestamp")

                val importedNote = Note(
                    uuid = uuid,
                    title = title,
                    content = content,
                    timestamp = timestamp
                )
                upsertSyncedNote(importedNote)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private suspend fun upsertSyncedNote(syncedNote: Note) {
        val existing = dao.getActiveNoteByUuid(syncedNote.uuid)
        if (existing != null) {
            if (syncedNote.timestamp > existing.timestamp) {
                dao.updateNote(syncedNote.copy(id = existing.id))
            }
        } else {
            dao.insertNote(syncedNote.copy(id = 0))
        }
    }
}
