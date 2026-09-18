package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalLlmSummaryTest {

    @Test
    fun `blank body yields empty prompt`() {
        assertTrue(LocalLlm.buildSummaryPrompt("").isEmpty())
        assertTrue(LocalLlm.buildSummaryPrompt("   \n\t ").isEmpty())
    }

    @Test
    fun `prompt embeds the body and summary instruction`() {
        val prompt = LocalLlm.buildSummaryPrompt("今天完成了录音转写功能")
        assertTrue(prompt.contains("笔记摘要助手"))
        assertTrue(prompt.contains("不超过 150 字"))
        assertTrue(prompt.contains("今天完成了录音转写功能"))
        assertTrue(prompt.endsWith("摘要："))
    }

    @Test
    fun `whitespace is collapsed and body trimmed`() {
        val body = "第一行\n\n\n    第二行  内容"
        val prompt = LocalLlm.buildSummaryPrompt(body)
        // consecutive newlines / spaces collapsed to single spaces
        assertFalse(prompt.contains("\n\n\n"))
        assertFalse(prompt.contains("     "))
        assertTrue(prompt.contains("第一行 第二行 内容"))
    }

    @Test
    fun `body longer than 3000 chars is truncated`() {
        val long = "字".repeat(5000)
        val prompt = LocalLlm.buildSummaryPrompt(long)
        // 3000 chars of body + prompt scaffolding; the model sees a bounded prompt
        assertTrue(prompt.length < 4000)
        assertTrue(prompt.contains("字".repeat(3000)))
    }

    @Test
    fun `summary prompt keeps plain content only`() {
        val body = "会议纪要\n- 事项A\n- 事项B"
        val prompt = LocalLlm.buildSummaryPrompt(body)
        assertTrue(prompt.contains("会议纪要 - 事项A - 事项B"))
        assertFalse(prompt.contains("\n- 事项"))
    }
}
