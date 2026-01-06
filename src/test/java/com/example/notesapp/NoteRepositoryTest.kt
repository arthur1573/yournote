package com.example.notesapp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FakeNoteDao : NoteDao {
    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    override fun getAll() = _notes

    override suspend fun insert(note: Note): Long {
        val list = _notes.value.toMutableList()
        val id = (list.maxOfOrNull { it.id } ?: 0L) + 1
        val withId = note.copy(id = id)
        list.add(0, withId)
        _notes.value = list
        return id
    }

    override suspend fun update(note: Note) {
        _notes.value = _notes.value.map { if (it.id == note.id) note else it }
    }

    override suspend fun delete(note: Note) {
        _notes.value = _notes.value.filterNot { it.id == note.id }
    }
}

class NoteRepositoryTest {
    @Test
    fun insertUpdateDelete_flowReflectsChanges() = runTest {
        val dao = FakeNoteDao()
        val repo = NoteRepository(dao)

        // initially empty
        assertEquals(0, repo.allNotes.first().size)

        // insert
        repo.insert(Note(title = "A", content = "B"))
        advanceUntilIdle()
        assertEquals(1, repo.allNotes.first().size)

        // update
        val note = repo.allNotes.first().first()
        repo.update(note.copy(title = "Updated"))
        advanceUntilIdle()
        assertEquals("Updated", repo.allNotes.first().first().title)

        // delete
        repo.delete(note.copy())
        advanceUntilIdle()
        assertEquals(0, repo.allNotes.first().size)
    }
}
