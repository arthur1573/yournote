package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Test

class NoteStatsTest {

    @Test
    fun `empty content has zero words chars and reading time`() {
        assertEquals(0, countWords(""))
        assertEquals(0, countChars(""))
        assertEquals(0, readingTimeMinutes(""))
    }

    @Test
    fun `countWords counts latin tokens`() {
        assertEquals(4, countWords("the quick brown fox"))
    }

    @Test
    fun `countWords counts each cjk char as one word`() {
        assertEquals(6, countWords("今天天气很好"))
    }

    @Test
    fun `countWords mixes cjk chars and latin tokens`() {
        // "hello" = 1 latin token; 世界 = 2 cjk chars
        assertEquals(3, countWords("hello 世界"))
    }

    @Test
    fun `countWords ignores punctuation and whitespace`() {
        assertEquals(4, countWords("你好，世界！"))
        assertEquals(2, countWords("foo, bar."))
    }

    @Test
    fun `countChars excludes whitespace only`() {
        assertEquals(3, countChars("a b\nc"))
    }

    @Test
    fun `readingTimeMinutes rounds up and is at least one`() {
        // 200 words at 200 wpm -> exactly 1
        assertEquals(1, readingTimeMinutes("word ".repeat(200).trim()))
        // 201 words -> 2 minutes
        assertEquals(2, readingTimeMinutes("word ".repeat(201).trim()))
        // tiny note -> at least 1
        assertEquals(1, readingTimeMinutes("hi"))
    }

    @Test
    fun `readingTimeMinutes respects custom wpm`() {
        // 100 words at 100 wpm -> 1; at 50 wpm -> 2
        val text = "word ".repeat(100).trim()
        assertEquals(1, readingTimeMinutes(text, wpm = 100))
        assertEquals(2, readingTimeMinutes(text, wpm = 50))
    }

    @Test
    fun `readingStats aggregates all three fields`() {
        val s = readingStats("hello 世界")
        assertEquals(3, s.words)
        assertEquals(7, s.chars) // hello(5) + 世界(2), space excluded
        assertEquals(1, s.readingMinutes)
    }
}
