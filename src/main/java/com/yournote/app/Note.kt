package com.yournote.app

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "notes", indices = [Index(value = ["uuid"], unique = true)])
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val uuid: String = UUID.randomUUID().toString(),
    val title: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    // Creation time; kept unchanged when the note is edited.
    val createdAt: Long = timestamp,
    // Last modification time; refreshed on every save.
    val updatedAt: Long = timestamp,
    // Pinned notes are sorted to the top of the list (OneNote-style pin).
    val pinned: Boolean = false,
    // Legacy column from the v10->v11 migration (per-note color feature was
    // removed again); kept only so the stored schema matches the migration.
    val color: Int = 0,
    // Paragraph indentation (spaces per paragraph, ';'-separated, one entry per
    // blank-line-separated paragraph). Rendered via TextIndent so soft-wrapped
    // continuation lines stay aligned with the paragraph; the stored text keeps
    // its original line breaks (auto-wrap preserved).
    val indents: String = "",
    // Null = active note; non-null = in trash, value is the deletion time.
    val deletedAt: Long? = null,
    // Reminder timestamp (epoch millis); null = no reminder. When set, an
    // alarm fires at this time and posts a notification that opens the note.
    val reminderAt: Long? = null,
    // Space-separated #tags shown under the title instead of inside the body.
    // Legacy notes keep #tags in the content until the next save.
    val tags: String = "",
    // Hidden notes never appear in the note list, the widget or the trash
    // badge; they are reachable only through a [[link]] from a visible note.
    // Imported multi-chapter sources use this so the table of contents stays
    // the single entry point while every chapter lives in its own note.
    val hidden: Boolean = false
)
