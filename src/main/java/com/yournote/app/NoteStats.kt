package com.yournote.app

/**
 * Lightweight note statistics: word / character counts and estimated reading
 * time. Pure logic with no Android dependencies so it can be unit-tested on the
 * JVM; the Statistics screen and note detail header can call these directly.
 *
 * Word counting is tuned for mixed Chinese/English notes:
 *  - each CJK character counts as one word (readers read them one by one);
 *  - each contiguous latin/digit token counts as one word;
 *  - punctuation and whitespace are ignored.
 */

private val CJK_CHAR = Regex("[\\u4e00-\\u9fff\\u3040-\\u30ff]")
private val LATIN_TOKEN = Regex("[A-Za-z0-9]+")

/** Number of readable "words": one per CJK char, one per latin/digit token. */
fun countWords(content: String): Int {
    if (content.isEmpty()) return 0
    return CJK_CHAR.findAll(content).count() + LATIN_TOKEN.findAll(content).count()
}

/** Non-whitespace character count (spaces and newlines excluded). */
fun countChars(content: String): Int = content.count { !it.isWhitespace() }

/**
 * Estimated reading time in whole minutes.
 *
 * @param wpm reading speed in "words" per minute (CJK chars count as words).
 * @return 0 when the note is empty, otherwise at least 1.
 */
fun readingTimeMinutes(content: String, wpm: Int = 200): Int {
    val words = countWords(content)
    if (words == 0) return 0
    require(wpm > 0) { "wpm must be positive" }
    val minutes = (words + wpm - 1) / wpm
    return minutes.coerceAtLeast(1)
}

/** Aggregated statistics for one note body. */
data class ReadingStats(
    val words: Int,
    val chars: Int,
    val readingMinutes: Int
)

/** Computes [ReadingStats] for the given note body content. */
fun readingStats(content: String, wpm: Int = 200): ReadingStats =
    ReadingStats(countWords(content), countChars(content), readingTimeMinutes(content, wpm))
