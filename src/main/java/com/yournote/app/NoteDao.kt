package com.yournote.app

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    // The note list hides imported chapter notes (hidden = 1); they stay
    // reachable through [[links]] from their table of contents.
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL AND hidden = 0 ORDER BY timestamp DESC")
    fun getActiveNotes(): Flow<List<Note>>

    /** Total number of active (non-deleted) visible notes; used for first-run seeding. */
    @Query("SELECT COUNT(*) FROM notes WHERE deletedAt IS NULL AND hidden = 0")
    suspend fun countActiveNotes(): Long

    /** One-shot snapshot of all active notes (visible only); used by seed-note sync. */
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL AND hidden = 0")
    suspend fun getActiveNotesOnce(): List<Note>

    /** Every live note, hidden ones included (import sync / link resolution). */
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL")
    suspend fun getActiveNotesWithHiddenOnce(): List<Note>

    /** Id + title of every live note, hidden included. Resolving a `[[link]]`
     *  only needs the title, and the chapter bodies are ~1 MB together, so a
     *  full-row read here made every tap stall. */
    @Query("SELECT id, title FROM notes WHERE deletedAt IS NULL")
    suspend fun getActiveTitleRows(): List<NoteTitleRow>

    /** Synchronous query for the home-screen widget (pinned first, then most
     * recently updated). Runs on a worker thread inside the provider. */
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL AND hidden = 0 ORDER BY pinned DESC, updatedAt DESC LIMIT 6")
    fun getRecentNotesForWidget(): List<Note>

    @Query("SELECT * FROM notes WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun getTrashNotes(): Flow<List<Note>>

    @Query("SELECT * FROM notes")
    suspend fun getAllNotesRaw(): List<Note>

    /**
     * uuid of every row on this device — archived chapters and trashed notes
     * included.
     *
     * The home screen's "not downloaded" mark asks "has this device ever stored
     * this file", but it used to be computed from the visible list only. The
     * guide's chapters are `hidden = 1`, so they never appear there: all 68 of
     * them sat in the cloud-only section even though they were already in the
     * database, and tapping download looked like it did nothing (the row came
     * back on the next refresh, because the note it wrote is hidden too).
     * Reading every uuid without decrypting a body keeps this cheap.
     */
    @Query("SELECT uuid FROM notes")
    fun getAllUuids(): Flow<List<String>>

    @Query("SELECT * FROM note_versions")
    suspend fun getAllVersionsRaw(): List<NoteVersion>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: Note): Long

    @Query("SELECT * FROM notes WHERE uuid = :uuid AND deletedAt IS NULL LIMIT 1")
    suspend fun getActiveNoteByUuid(uuid: String): Note?

    @Query("SELECT * FROM notes WHERE deletedAt IS NULL AND title = :title LIMIT 1")
    suspend fun getActiveNoteByTitle(title: String): Note?

    /** Case-insensitive, whitespace-trimmed title lookup for [[backlinks]] so a
     *  hand-typed `[[note name]]` still resolves when case or spacing differs. */
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL AND LOWER(TRIM(title)) = LOWER(TRIM(:title)) LIMIT 1")
    suspend fun getActiveNoteByTitleCI(title: String): Note?

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: Int): Note?

    @Update
    suspend fun updateNote(note: Note)

    @Delete
    suspend fun deleteNote(note: Note)

    @Query("UPDATE notes SET deletedAt = :time WHERE id = :id")
    suspend fun softDeleteNote(id: Int, time: Long)

    @Query("UPDATE notes SET deletedAt = NULL WHERE id = :id")
    suspend fun restoreNote(id: Int)

    /**
     * Restore from trash and stamp the row as just edited. Without a fresh
     * updatedAt the LWW merge can still lose the restored note to a stale
     * remote copy; touching the timestamp makes this device the winner.
     */
    @Query("UPDATE notes SET deletedAt = NULL, updatedAt = :time WHERE id = :id")
    suspend fun restoreNoteAndTouch(id: Int, time: Long)

    @Query("UPDATE notes SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Int, pinned: Boolean)

    @Query("UPDATE notes SET reminderAt = :reminderAt WHERE id = :id")
    suspend fun setReminder(id: Int, reminderAt: Long?)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteForever(id: Int)

    /** Trash rows whose 30 days are up; the caller deletes their cloud files
     *  before calling [purgeTrash], which only touches the local table. */
    @Query("SELECT * FROM notes WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff")
    suspend fun getTrashBefore(cutoff: Long): List<Note>

    @Query("DELETE FROM notes WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff")
    suspend fun purgeTrash(cutoff: Long)

    @Query("DELETE FROM notes WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    // ─── Version history (OneNote-style snapshots) ────────────────────────

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVersion(version: NoteVersion)

    /** Newest first. */
    @Query("SELECT * FROM note_versions WHERE noteId = :noteId ORDER BY createdAt DESC, id DESC")
    suspend fun getVersions(noteId: Int): List<NoteVersion>

    @Query("SELECT COUNT(*) FROM note_versions WHERE noteId = :noteId")
    suspend fun countVersions(noteId: Int): Int

    /** Keep only the newest [keep] snapshots for a note (oldest dropped). */
    @Query("DELETE FROM note_versions WHERE noteId = :noteId AND id NOT IN (SELECT id FROM note_versions WHERE noteId = :noteId ORDER BY createdAt DESC, id DESC LIMIT :keep)")
    suspend fun trimVersions(noteId: Int, keep: Int)

    @Query("DELETE FROM note_versions WHERE noteId = :noteId")
    suspend fun deleteVersionsForNote(noteId: Int)

    // ---- Templates ----

    @Query("SELECT * FROM templates ORDER BY sortOrder ASC, id ASC")
    fun getTemplates(): Flow<List<TemplateEntity>>

    @Query("SELECT COUNT(*) FROM templates")
    suspend fun countTemplates(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(t: TemplateEntity): Long

    @Update
    suspend fun updateTemplate(t: TemplateEntity)

    @Query("DELETE FROM templates WHERE id = :id")
    suspend fun deleteTemplate(id: Int)
}

/** Projection used by `[[link]]` resolution: titles only, no bodies. */
data class NoteTitleRow(val id: Int, val title: String)
