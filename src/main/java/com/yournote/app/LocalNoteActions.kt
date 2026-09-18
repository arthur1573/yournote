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

    // ─── Autonomous agent actions ──────────────────────────────────

    /** Parsed autonomous action from the model's answer. */
    sealed class AgentAction {
        /** [搜索:关键词] — retrieve matching notes and answer from them. */
        data class Search(val keyword: String) : AgentAction()

        /** [创建笔记: 标题]…[笔记结束] — create a note (existing format). */
        data class Create(val title: String, val body: String) : AgentAction()
    }

    /** Parses [搜索:/[search:/[Search:/[查找: keywords (Chinese or English). */
    fun parseSearch(answer: String): String? {
        val openers = listOf("[搜索:", "[搜索：", "【搜索:", "【搜索：",
            "[search:", "[Search:", "[查找:", "[查找：", "[look up:", "[Look up:")
        for (opener in openers) {
            val idx = answer.indexOf(opener)
            if (idx < 0) continue
            val rest = answer.substring(idx + opener.length).trimStart()
            val end = listOf("]", "】", "\n").map { rest.indexOf(it) }.filter { it >= 0 }.minOrNull() ?: rest.length
            val kw = rest.substring(0, end).trim().trimEnd(']', '】')
            if (kw.isNotBlank() && kw.length <= 60) return kw
        }
        return null
    }

    /** Strip every agent action block so the model's plain prose stays visible. */
    fun stripActions(answer: String): String {
        var out = answer
            .replace(Regex("\\[搜索[:：][^\\]\\n]*[\\]】]"), "")
            .replace(Regex("\\[search[:：][^\\]\\n]*\\]", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\[查找[:：][^\\]\\n]*[\\]】]"), "")
            .replace(Regex("\\[look up[:：][^\\]\\n]*\\]", RegexOption.IGNORE_CASE), "")
        out = out.replace(Regex("\\[创建笔记[:：][^\\]\\n]*[\\]】][\\s\\S]*?(\\[笔记结束\\]|【笔记结束】|\\[结束\\]|\\[note end\\]|\\[Note end\\]|\\[end\\]|\\[End\\])"), "")
            .replace(Regex("\\[(create( a)? note|Create( a)? note|note|Note)[:：][^\\]\\n]*[\\]】][\\s\\S]*?(\\[笔记结束\\]|【笔记结束】|\\[结束\\]|\\[note end\\]|\\[Note end\\]|\\[end\\]|\\[End\\])"), "")
        return out.trim()
    }

    /** Builds the context block fed back to the model after a search action. */
    fun buildSearchContext(keyword: String, hits: List<LocalAnswerEngine.Hit>, notesById: Map<Int, Note>): String {
        if (hits.isEmpty()) return "没有找到与“$keyword”相关的笔记。"
        val sb = StringBuilder("根据“$keyword”搜索到以下笔记：\n")
        hits.take(4).forEach { hit ->
            val note = notesById[hit.noteId]
            sb.append("【").append(hit.title).append("】")
            if (note != null) {
                val body = note.content.trim().take(400)
                if (body.isNotBlank()) sb.append("\n").append(body)
            }
            sb.append("\n")
        }
        return sb.toString()
    }
}
