package com.yournote.app

/**
 * Fully-offline "ask my notes" engine.
 *
 * No LLM, no network, no model files: the query is tokenized locally
 * (ASCII words kept whole, CJK runs split into bigrams for better recall)
 * and every note is scored by keyword hits (title hits weighted higher).
 * The answer is assembled by rules — an opening summary line, key sentences
 * extracted from the matched notes, and the ranked note list — so it is an
 * honest, on-device "chat with your notes" rather than AI-generated prose.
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
        val notes: List<Hit>,
        /** Key sentences (with matched keywords) extracted from the hits,
         *  deduplicated — the "body" of the local answer. */
        val points: List<String>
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

    /** Splits text into sentences on common Chinese/ASCII sentence enders. */
    private fun splitSentences(text: String): List<String> {
        val out = mutableListOf<String>()
        var start = 0
        for (i in text.indices) {
            val c = text[i]
            if (c == '。' || c == '！' || c == '？' || c == '!' || c == '?' || c == '；' || c == ';' || c == '\n') {
                val s = text.substring(start, i).trim()
                if (s.length >= 4) out.add(s)
                start = i + 1
            }
        }
        val last = text.substring(start).trim()
        if (last.length >= 4) out.add(last)
        return out
    }

    /** Runs the query against every note and returns a rule-based answer. */
    fun answer(query: String, notes: List<Note>): Answer {
        val q = query.trim()
        val keywords = tokenize(q)
        if (q.isEmpty() || keywords.isEmpty()) return Answer(q, emptyList(), 0, emptyList(), emptyList())

        val hits = mutableListOf<Hit>()
        var totalHits = 0
        val pointSet = LinkedHashSet<String>()
        for (note in notes) {
            val content = note.content
            if (content.isBlank() && note.title.isBlank()) continue
            var score = 0
            val snippets = LinkedHashSet<String>()
            for (kw in keywords) {
                if (kw.isEmpty()) continue
                // Pure-digit tokens (e.g. "9", "7" from "9*7", or the digits in
                // "12月8日") only overlap incidentally and must not count as a
                // citation signal — otherwise math queries surface a Sources
                // panel for any note that happens to contain the same digits.
                if (kw.all { it.isDigit() }) continue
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
            // Only treat a note as a real citation when the query hits it
            // meaningfully (title hit = 6, or >= 2 body matches). A single
            // incidental bigram overlap (e.g. digits in 12*8) is not a
            // citation and should not surface a Sources panel.
            if (score >= 2) {
                hits.add(
                    Hit(
                        noteId = note.id,
                        title = note.title.ifBlank { stringsUntitled() },
                        snippet = snippets.take(2).joinToString(" … "),
                        score = score
                    )
                )
                // Key sentences: complete sentences containing any keyword.
                for (sentence in splitSentences(content)) {
                    if (keywords.any { sentence.contains(it, ignoreCase = true) }) pointSet.add(sentence)
                }
            }
        }
        hits.sortByDescending { it.score }
        return Answer(
            query = q,
            keywords = keywords,
            totalHits = totalHits,
            notes = hits.take(12),
            points = pointSet.take(6)
        )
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
