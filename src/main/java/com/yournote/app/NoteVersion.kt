package com.yournote.app

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Automatic snapshot of a note (OneNote-style version history).
 *
 * A snapshot is captured right before a save changes an existing note, so the
 * list shows "what the note looked like before". Tapping a version restores
 * its title/content/indents into the note. Kept at most [MAX_PER_NOTE] per
 * note (oldest dropped) to bound storage.
 */
@Entity(
    tableName = "note_versions",
    foreignKeys = [ForeignKey(
        entity = Note::class,
        parentColumns = ["id"],
        childColumns = ["noteId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("noteId")]
)
data class NoteVersion(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val noteId: Int,
    val title: String,
    val content: String,
    val indents: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val MAX_PER_NOTE = 30
    }
}
