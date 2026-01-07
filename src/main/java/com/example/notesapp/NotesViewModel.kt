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

class NotesViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val dao = db.noteDao()

    private val _notes = dao.getAllNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<Note>> = _notes

    private var autoSaveJob: Job? = null

    // This ID is used to track the currently edited note for auto-saving
    private var currentNoteId: Int = 0

    fun setCurrentNoteId(id: Int) {
        currentNoteId = id
    }

    fun autoSaveNote(title: String, content: String) {
        // Cancel any pending save job
        autoSaveJob?.cancel()
        
        // Start a new job with a delay
        autoSaveJob = viewModelScope.launch {
            delay(500) // Debounce for 500ms
            if (title.isNotBlank() || content.isNotBlank()) {
                val timestamp = System.currentTimeMillis()
                // If currentNoteId is 0, it means it's a new note. 
                // However, auto-saving a new note repeatedly will create duplicates if we don't capture the new ID.
                // For simplicity in auto-save, we treat 0 as "insert new" and expect the DAO to handle it,
                // but effectively we need to know the ID after first insert to become an update.
                
                // Strategy: 
                // If currentNoteId == 0, insert it. The next time, we need the ID. 
                // Since Room's insert returns the ID, we can update currentNoteId.
                
                val note = Note(id = currentNoteId, title = title, content = content, timestamp = timestamp)
                val newId = dao.insertNote(note)
                if (currentNoteId == 0) {
                    currentNoteId = newId.toInt()
                }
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
}