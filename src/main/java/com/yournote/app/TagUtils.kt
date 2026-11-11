package com.yournote.app

/**
 * Tag helpers.
 *
 * Tags are pure metadata: they live in the note's `tags` column and are written
 * only by the tag dialog / auto-tag action. The note body is never scanned for
 * `#tag` any more — a `#` typed in prose (C#, an issue number, "#1 结论",
 * Markdown headings) stays exactly as the user wrote it and never turns into a
 * tag on save.
 */

/** Tags of a note, read from the dedicated column only. */
fun noteTags(note: Note): List<String> =
    note.tags.split(' ').map { it.trim() }.filter { it.isNotBlank() }
