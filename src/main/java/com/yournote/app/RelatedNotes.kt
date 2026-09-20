package com.yournote.app

/**
 * Lightweight "related notes" recommender — fully offline, no model needed.
 *
 * Scores two notes by lexical overlap: Chinese bigrams + whitespace-punctuation
 * tokens. Good enough to surface notes that actually share terminology, which
 * is exactly what local-first users want when browsing a growing vault.
 */
object RelatedNotes {

    private val STOP = setOf(
        "the", "a", "an", "and", "or", "of", "to", "in", "is", "are", "be",
        "的", "了", "和", "是", "在", "我", "有", "也", "就", "都", "而",
        "及", "与", "或", "一个", "我们", "你", "他", "她", "它", "这", "那"
    )

    /** Extract a multiset-ish set of meaningful tokens from [text]. */
    private fun tokens(text: String): Set<String> {
        // Lowercase, keep CJK letters and latin/digit runs.
        val lower = text.lowercase()
        val out = LinkedHashSet<String>()
        // CJK bigrams (sliding 2-char window)
        val cjk = Regex("[\\u4e00-\\u9fa5]{2,}").findAll(lower).map { it.value }.joinToString("")
        for (i in 0 until cjk.length - 1) {
            out.add(cjk.substring(i, i + 2))
        }
        // Latin / digit words
        Regex("[a-z0-9]{2,}").findAll(lower).forEach { m ->
            val w = m.value
            if (w !in STOP) out.add(w)
        }
        return out
    }

    /** Jaccard-ish similarity in [0,1]; title overlap doubles the score. */
    fun score(a: String, b: String): Double {
        if (a.isBlank() || b.isBlank()) return 0.0
        val sa = tokens(a)
        val sb = tokens(b)
        if (sa.isEmpty() || sb.isEmpty()) return 0.0
        val inter = (sa intersect sb).size
        val union = (sa union sb).size
        return if (union == 0) 0.0 else inter.toDouble() / union
    }

    /**
     * Return up to [limit] notes from [candidates] most related to [current],
     * excluding the current note itself and requiring a non-trivial overlap.
     */
    fun suggest(current: Note, candidates: List<Note>, limit: Int = 5): List<Pair<Note, Double>> {
        val curBody = runCatching { E2eeManager.decryptText(current.content) }.getOrDefault("")
        val curTitle = runCatching { E2eeManager.decryptText(current.title) }.getOrDefault("")
        val curTokens = tokens(curTitle + " " + curBody)
        if (curTokens.isEmpty()) return emptyList()
        return candidates
            .filter { it.id != current.id && it.deletedAt == null }
            .map { n ->
                val body = runCatching { E2eeManager.decryptText(n.content) }.getOrDefault("")
                val title = runCatching { E2eeManager.decryptText(n.title) }.getOrDefault("")
                val nt = tokens(title + " " + body)
                val inter = (curTokens intersect nt).size
                val union = (curTokens union nt).size
                // title tokens weigh more: if any bigram from the title overlaps,
                // add a bonus.
                val bonus = if (tokens(curTitle).isNotEmpty() &&
                    (tokens(curTitle) intersect nt).isNotEmpty()
                ) 0.05 else 0.0
                n to (if (union == 0) 0.0 else inter.toDouble() / union + bonus)
            }
            .filter { it.second > 0.02 }
            .sortedByDescending { it.second }
            .take(limit)
    }
}
