package com.yournote.app

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString

/**
 * Tag helpers shared by storage, editor and home screen.
 *
 * Tags live in a dedicated `tags` column (space-separated); legacy notes that
 * predate the column keep their `#tag` lines in the content until next save.
 * `noteTags` prefers the column and falls back to parsing the content.
 */

val CONTENT_TAG_REGEX = Regex("#([\\p{L}\\p{N}_-]+)")

/** Ordered, de-duplicated #tags parsed from content text. */
fun extractContentTags(content: String): List<String> {
    val out = linkedSetOf<String>()
    CONTENT_TAG_REGEX.findAll(content).forEach { m -> out.add(m.groupValues[1]) }
    return out.toList()
}

/** A "tag line" is a whole line made only of #tags (e.g. "#工作 #灵感"). */
private val TAG_LINE_REGEX = Regex("(?m)^[ \\t]*(?:#[\\p{L}\\p{N}_-]+[ \\t]*)+$")

/** Removes tag-only lines from content (kept as the notes' metadata instead). */
fun removeTagLines(content: String): String {
    val cleaned = content.replace(TAG_LINE_REGEX, "")
        .replace(Regex("\n{3,}"), "\n\n")
        .trimEnd()
    return if (cleaned.isEmpty()) "" else cleaned + "\n"
}

/** Same as [removeTagLines] but keeps the annotation spans (bold, links,
 *  tag colors) of the surviving text. Used by the editor's display layer so
 *  the body never shows #tag lines while still rendering formatted text. */
fun removeTagLinesAnnotated(ann: AnnotatedString): AnnotatedString {
    val text = ann.text
    val dropRanges = mutableListOf<IntRange>()
    TAG_LINE_REGEX.findAll(text).forEach { m ->
        var end = m.range.last + 1
        if (end < text.length && text[end] == '\n') end++
        dropRanges.add(m.range.first until end)
    }
    if (dropRanges.isEmpty()) return ann
    return buildAnnotatedString {
        var cursor = 0
        for (r in dropRanges) {
            if (r.first > cursor) {
                append(ann.subSequence(cursor, r.first))
            }
            cursor = r.last + 1
        }
        if (cursor < text.length) {
            append(ann.subSequence(cursor, text.length))
        }
    }
}

/** Strips every occurrence of #tag from the content, keeping surrounding
 *  line breaks / spaces, then collapses runs of blank lines. */
fun removeTagFromContent(content: String, tag: String): String {
    val re = Regex("(^|\\s)#" + Regex.escape(tag) + "(?![\\p{L}\\p{N}_-])")
    var out = content.replace(re) { m -> m.value.first().toString() }
    return out.replace(Regex("\n{3,}"), "\n\n")
}

/** Tags of a note: dedicated column first, legacy content tags as fallback. */
fun noteTags(note: Note): List<String> {
    val fromColumn = note.tags.split(' ').map { it.trim() }.filter { it.isNotBlank() }
    if (fromColumn.isNotEmpty()) return fromColumn
    return extractContentTags(note.content)
}

/** Extracts tags from content and builds the space-separated column value. */
fun tagsColumnFrom(content: String): String = extractContentTags(content).joinToString(" ")

/** Value for the tags column on save. A `#tag` line in the body always wins;
 *  an empty extraction keeps whatever was stored before, because the editor
 *  re-saves the cleaned body (tags live in the column) when a note is opened —
 *  overwriting with "" there would silently delete every tag. Clearing tags is
 *  an explicit action and goes through the tags dialog instead. */
fun resolveTagsForSave(contentTags: String, existingTags: String?): String =
    if (contentTags.isNotEmpty()) contentTags else existingTags.orEmpty()
