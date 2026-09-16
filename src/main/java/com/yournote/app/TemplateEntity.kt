package com.yournote.app

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A note template. Built-in templates are seeded on first launch with
 *  isSystem=true (editable, not deletable); user templates are free-form. */
@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val content: String,
    val isSystem: Boolean = false,
    val sortOrder: Int = 0
)
