package com.yournote.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The auto-upload path strips any note title / body before the log leaves the
 * device. The logger already records mostly shapes and counts; these tests pin
 * the few free-text slots that still existed at the upload exit.
 */
class LogSanitizeTest {

    @Test
    fun noteBodyFirstLineIsRedacted() {
        val line = "[sync] conflict-judge uuid=27a88cec lFirst=胡萝卜文集正文前二十四字 rFirst=另一篇正文开头 lInR=true"
        val out = DebugLog.sanitize(line)
        assertFalse(out.contains("胡萝卜文集正文前二十四字"))
        assertFalse(out.contains("另一篇正文开头"))
        assertTrue(out.contains("lFirst=<redacted>"))
        assertTrue(out.contains("rFirst=<redacted>"))
        // Structural fields survive.
        assertTrue(out.contains("uuid=27a88cec"))
        assertTrue(out.contains("lInR=true"))
    }

    @Test
    fun notePathKeepsOnlyUuidStem() {
        val line = "[dl] blob abc12345 (notes/胡萝卜文集3-27a88cec.md) -> not found"
        val out = DebugLog.sanitize(line)
        assertFalse(out.contains("胡萝卜文集3"))
        assertTrue(out.contains("notes/27a88cec.md"))
    }

    @Test
    fun apiResponseBodyIsRedacted() {
        val line = "[auth] pat rejected code=403 body={\"login\":\"arthur1573\",\"email\":\"x@y.z\"}"
        val out = DebugLog.sanitize(line)
        assertFalse(out.contains("arthur1573"))
        assertFalse(out.contains("x@y.z"))
        assertTrue(out.contains("body=<redacted>"))
        assertTrue(out.contains("code=403"))
    }

    @Test
    fun dialogOnScreenTextIsRedacted() {
        val line = "[dlg] show=home.feed-url text=https://example.com/feed 正文标题"
        val out = DebugLog.sanitize(line)
        assertFalse(out.contains("正文标题"))
        assertTrue(out.contains("text=<redacted>"))
        assertTrue(out.contains("show=home.feed-url"))
    }

    @Test
    fun urlIsReplaced() {
        val line = "[feed] source=https://example.com/a/b title=周刊"
        val out = DebugLog.sanitize(line)
        assertFalse(out.contains("https://example.com/a/b"))
        assertTrue(out.contains("<url>"))
    }

    @Test
    fun jsonFragmentDoesNotThrowOnBraceRegex() {
        // Regression: the JSON-fragment regex used a bare closing brace
        // "\{[^{}]*}" which the Android regex engine rejects with
        // PatternSyntaxException; sanitize must never throw on a plain line.
        val line = "[http] resp {\"sha\":\"da0c4eb8\",\"size\":123} ok=true"
        val out = DebugLog.sanitize(line)
        assertTrue(out.contains("<json>"))
        assertTrue(out.contains("ok=true"))
    }

    @Test
    fun stackFrameFileDroppedClassKept() {
        val line = "[sync] pull error IOException: timeout @ GitHubNotes.fetch(GitHubNotes.kt:128)"
        val out = DebugLog.sanitize(line)
        assertFalse(out.contains("GitHubNotes.kt:128"))
        assertTrue(out.contains("GitHubNotes.fetch"))
        assertTrue(out.contains("IOException"))
    }
}
