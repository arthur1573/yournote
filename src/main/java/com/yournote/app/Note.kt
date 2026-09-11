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
    // Null = active note; non-null = in trash, value is the deletion time.
    val deletedAt: Long? = null
)
