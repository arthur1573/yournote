package com.yournote.app

import android.content.Context
import java.io.File

/**
 * Audio attachments (voice notes) for notes.
 *
 * A note's content stores audio as inline marks like `[aud:aud_1234_5678.m4a|23]`
 * where the trailing number is the recording length in seconds. The actual
 * files live in the app-private `files/audio` directory (same private-storage
 * model as ImageStore), so recordings stay local and need no storage permission.
 */
object AudioStore {

    const val MARK_PATTERN = "\\[aud:([^\\]]+)\\]"
    val MARK_REGEX = Regex(MARK_PATTERN)

    fun audioDir(context: Context): File =
        File(context.filesDir, "audio").apply { mkdirs() }

    fun audioFile(context: Context, fileName: String): File =
        File(audioDir(context), fileName)

    /** Move a just-recorded temp file into app storage; returns the file name. */
    fun saveRecording(context: Context, tempFile: File): String? {
        return try {
            val fileName = "aud_${System.currentTimeMillis()}_${(1000..9999).random()}.m4a"
            val out = audioFile(context, fileName)
            tempFile.copyTo(out, overwrite = true)
            tempFile.delete()
            fileName
        } catch (e: Exception) {
            null
        }
    }

    /** All file names referenced by [content]'s audio marks, in order. */
    fun extractAudioNames(content: String): List<String> =
        MARK_REGEX.findAll(content)
            .map { it.value.substring(5, it.value.lastIndexOf('|').takeIf { i -> i > 0 } ?: it.value.length - 1) }
            .toList()

    /** Recording length in seconds from a mark like `[aud:file.m4a|23]`. */
    fun secondsOf(mark: String): Int {
        val pipe = mark.indexOf('|')
        if (pipe <= 0) return 0
        val end = mark.indexOf(']', pipe)
        if (end < 0) return 0
        return mark.substring(pipe + 1, end).toIntOrNull() ?: 0
    }

    /** Removes audio marks (used for list previews and clean exports). */
    fun cleanContent(content: String): String =
        content.replace(MARK_REGEX, "")

    /** Replaces audio marks with equal-length spaces so match indexes stay aligned. */
    fun maskAudioMarks(content: String): String =
        content.replace(MARK_REGEX) { " ".repeat(it.value.length) }

    /** Human-readable length: "1:23". */
    fun formatDuration(seconds: Int): String {
        val m = seconds / 60
        val s = seconds % 60
        return "$m:${s.toString().padStart(2, '0')}"
    }
}
