package com.yournote.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Note operations triggered from inside the Ask chat.
 *
 * The on-device model can't call functions, so it emits a simple structured
 * block when the user asks it to create a note:
 *
 *   [创建笔记: 标题]
 *   笔记正文…
 *   [笔记结束]
 *
 * This object parses that block out of the finished answer and inserts the
 * note (E2EE-aware), then the chat shows a confirmation that opens the note.
 */
object LocalNoteActions {

    /** Parsed create request: title + body. Null when the answer has none. */
    fun parseCreate(answer: String): Pair<String, String>? {
        val openers = listOf(
            "[创建笔记:", "[创建笔记：", "【创建笔记:", "【创建笔记：", "【创建笔记】",
            "[create a note:", "[create note:", "[Create a note:", "[Create note:", "[note:", "[Note:"
        )
        for (opener in openers) {
            val idx = answer.indexOf(opener)
            if (idx < 0) continue
            val rest = answer.substring(idx + opener.length).trimStart()
            // Title runs until a closing bracket (any style) or a newline.
            val titleEnd = listOf("】", "]", "\n").map { rest.indexOf(it) }
                .filter { it >= 0 }
                .minOrNull() ?: rest.length
            val title = rest.substring(0, titleEnd)
                .removeSuffix("】").removeSuffix("]").trim()
            if (title.isBlank()) return null
            // Body starts right after the title's closing bracket (skip any
            // leftover separators and the first newline).
            var bodyStart = titleEnd
            while (bodyStart < rest.length &&
                (rest[bodyStart] == ']' || rest[bodyStart] == '】' || rest[bodyStart] == '\n')
            ) {
                bodyStart++
            }
            val body = rest.substring(bodyStart)
                .trim()
                .substringBefore("[笔记结束]")
                .substringBefore("【笔记结束】")
                .substringBefore("[结束]")
                .substringBefore("[note end]")
                .substringBefore("[Note end]")
                .substringBefore("[end]")
                .substringBefore("[End]")
                .trim()
            return title to (body.ifBlank { title })
        }
        return null
    }

    /** Inserts the note through the E2EE layer. Null when locked or failed. */
    suspend fun create(context: Context, title: String, content: String): Note? {
        return withContext(Dispatchers.IO) {
            if (E2eeManager.isLocked(context)) return@withContext null
            val now = System.currentTimeMillis()
            val dao = AppDatabase.getDatabase(context).noteDao()
            val note = Note(
                title = E2eeManager.encryptText(title),
                content = E2eeManager.encryptText(content),
                timestamp = now,
                createdAt = now,
                updatedAt = now
            )
            dao.insertNote(note)
            // Refresh widgets so a newly created note appears there too.
            runCatching { NoteWidgetProvider.notifyChanged(context) }
            note.copy(title = E2eeManager.decryptText(note.title))
        }
    }
}
