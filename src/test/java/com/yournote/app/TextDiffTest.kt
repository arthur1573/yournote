package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextDiffTest {

    @Test
    fun identicalTextHasNoChanges() {
        val lines = TextDiff.diff("a\nb\nc", "a\nb\nc")
        assertEquals(3, lines.size)
        assertTrue(lines.all { it.kind == TextDiff.Kind.SAME })
        assertEquals(0 to 0, TextDiff.count(lines))
    }

    @Test
    fun addedLineIsReportedOnce() {
        val lines = TextDiff.diff("a\nc", "a\nb\nc")
        assertEquals(1 to 0, TextDiff.count(lines))
        assertTrue(lines.any { it.kind == TextDiff.Kind.ADDED && it.text == "b" })
    }

    @Test
    fun replacedLineShowsOldAndNew() {
        val lines = TextDiff.diff("keep\nold line\nkeep2", "keep\nnew line\nkeep2")
        assertEquals(1 to 1, TextDiff.count(lines))
        assertTrue(lines.any { it.kind == TextDiff.Kind.REMOVED && it.text == "old line" })
        assertTrue(lines.any { it.kind == TextDiff.Kind.ADDED && it.text == "new line" })
        // Unchanged neighbours survive in order.
        assertEquals("keep", lines.first().text)
    }

    @Test
    fun chapterSizedRevisionKeepsCommonBody() {
        val body = (1..40).joinToString("\n") { "line $it" }
        val edited = body.replace("line 12", "line 12 (revised)")
        val lines = TextDiff.diff(body, edited)
        assertEquals(1 to 1, TextDiff.count(lines))
        assertEquals(41, lines.size)
    }

    @Test
    fun oversizedTextFallsBackWithoutThrowing() {
        val big = (1..1300).joinToString("\n") { "x$it" }
        val other = (1..1300).joinToString("\n") { "y$it" }
        val lines = TextDiff.diff(big, other)
        assertTrue(lines.isNotEmpty())
        assertEquals(1300 to 1300, TextDiff.count(lines))
    }
}
