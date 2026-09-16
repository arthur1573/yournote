package com.yournote.app

/**
 * Fully-offline "ask my notes" engine.
 *
 * No LLM, no network, no model files: the query is tokenized locally
 * (ASCII words kept whole, CJK runs split into bigrams for better recall)
 * and every note is scored by keyword hits (title hits weighted higher).
 * The answer is assembled by rules — matched notes, extracted snippets and
 * a hit summary — so it is honest about being a retrieval-based, local
 * answer rather than AI-generated prose.
 */
object LocalAnswerEngine {

    data class Hit(
        val noteId: Int,
        val title: String,
        val snippet: String,
        val score: Int
    )

    data class Answer(
        val query: String,
        val keywords: List<String>,
        val totalHits: Int,
        val notes: List<Hit>
    )

    private val CJK = Regex("[\u4e00-\u9fff\u3400-\u4dbf]")
    private val TOKEN = Regex("[A-Za-z0-9_]+")

    /** Splits a query into search keywords: ASCII words whole, CJK runs as
     *  bigrams (keeps recall for typical 2-4 char Chinese queries). */
    fun tokenize(query: String): List<String> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()
        var i = 0
        while (i < q.length) {
            if (CJK.matches(q[i].toString())) {
                var j = i
                while (j < q.length && CJK.matches(q[j].toString())) j++
                val run = q.substring(i, j)
                if (run.length == 1) out.add(run)
                else {
                    for (k in 0 until run.length - 1) out.add(run.substring(k, k + 2))
                }
                i = j
            } else if (q[i].isLetterOrDigit() || q[i] == '_') {
                val m = TOKEN.find(q, i)
                if (m != null) {
                    out.add(m.value)
                    i = m.range.last + 1
                } else i++
            } else {
                i++
            }
        }
        return out.toList()
    }

    /** Runs the query against every note and returns ranked hits. */
    fun answer(query: String, notes: List<Note>): Answer {
        val q = query.trim()
        val keywords = tokenize(q)
        if (q.isEmpty() || keywords.isEmpty()) return Answer(q, emptyList(), 0, emptyList())

        val hits = mutableListOf<Hit>()
        var totalHits = 0
        for (note in notes) {
            val content = note.content
            if (content.isBlank() && note.title.isBlank()) continue
            var score = 0
            val snippets = LinkedHashSet<String>()
            for (kw in keywords) {
                if (kw.isEmpty()) continue
                // Title hits weigh more (a titled note about the topic is
                // more relevant than a passing mention in the body).
                if (note.title.contains(kw, ignoreCase = true)) {
                    score += 6
                    totalHits++
                }
                var idx = content.indexOf(kw, ignoreCase = true)
                var cnt = 0
                while (idx >= 0) {
                    cnt++
                    totalHits++
                    snippets.add(snippetOf(content, idx, kw.length))
                    idx = content.indexOf(kw, idx + kw.length, ignoreCase = true)
                    if (cnt >= 4) break
                }
                score += cnt
            }
            if (score > 0) {
                hits.add(
                    Hit(
                        noteId = note.id,
                        title = note.title.ifBlank { stringsUntitled() },
                        snippet = snippets.take(2).joinToString(" … "),
                        score = score
                    )
                )
            }
        }
        hits.sortByDescending { it.score }
        return Answer(q, keywords, totalHits, hits.take(12))
    }

    private fun snippetOf(text: String, idx: Int, len: Int): String {
        val start = (idx - 18).coerceAtLeast(0)
        val end = (idx + len + 18).coerceAtMost(text.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < text.length) "…" else ""
        return prefix + text.substring(start, end).replace('\n', ' ') + suffix
    }

    private fun stringsUntitled(): String = "Untitled"
}
