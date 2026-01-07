package com.example.notesapp

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class NotesViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val dao = db.noteDao()

    private val _notes = dao.getAllNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<Note>> = _notes

    private var autoSaveJob: Job? = null
    private var currentNoteId: Int = 0

    fun setCurrentNoteId(id: Int) {
        currentNoteId = id
    }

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
                val timestamp = System.currentTimeMillis()
                
                if (currentNoteId == 0) {
                    val note = Note(title = title, content = content, timestamp = timestamp)
                    val newId = dao.insertNote(note)
                    currentNoteId = newId.toInt()
                } else {
                    val existing = dao.getNoteByUuid(getNoteById(currentNoteId)?.uuid ?: "")
                    if (existing != null) {
                        val updated = existing.copy(title = title, content = content, timestamp = timestamp)
                        dao.updateNote(updated)
                    } else {
                         val note = Note(title = title, content = content, timestamp = timestamp)
                         val newId = dao.insertNote(note)
                         currentNoteId = newId.toInt()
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
            dao.deleteNote(note)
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
        return EncryptionUtils.encrypt(jsonString) // Encrypt before returning
    }

    fun importNotesFromJson(encryptedJson: String) {
        viewModelScope.launch {
            try {
                val json = EncryptionUtils.decrypt(encryptedJson) // Decrypt first
                val jsonArray = JSONArray(json as String) // Cast to String explicitly to avoid ambiguity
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
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private suspend fun upsertSyncedNote(syncedNote: Note) {
        val existing = dao.getNoteByUuid(syncedNote.uuid)
        if (existing != null) {
            // Intelligent Merge: Only overwrite if imported note is newer
            if (syncedNote.timestamp > existing.timestamp) {
                dao.updateNote(syncedNote.copy(id = existing.id))
            }
        } else {
            // Insert new note (ID 0 lets Room auto-generate)
            dao.insertNote(syncedNote.copy(id = 0))
        }
    }
}