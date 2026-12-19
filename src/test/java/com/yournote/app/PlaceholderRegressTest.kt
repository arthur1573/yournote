package com.yournote.app

import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 回归：前导空行 + 正文不应触发占位符；只有真正空笔记才显示。 */
class PlaceholderRegressTest {

    private fun text(t: String) = Block.Text(TextFieldValue(t))

    @Test
    fun `leading blank blocks do not hide following paragraphs`() {
        val blocks = listOf(text(""), text(""), text("第一段正文"), text(""), text("第二段正文"))
        assertFalse(showPlaceholder(blocks, 0))
    }

    @Test
    fun `single empty block shows placeholder`() {
        assertTrue(showPlaceholder(listOf(text("")), 0))
    }

    @Test
    fun `blank note with only empty blocks shows placeholder`() {
        assertTrue(showPlaceholder(listOf(text(""), text("")), 0))
    }

    @Test
    fun `non-empty first block never shows placeholder`() {
        val blocks = listOf(text("已有正文"), text(""))
        assertFalse(showPlaceholder(blocks, 0))
    }
}
