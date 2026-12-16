package com.yournote.app

import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 回归：正文里添加的空行，返回再打开后不能消失。
 * 推送经过编辑器模型（parseBlocks -> blocksToContent）后，空行（含连续空行、
 * 列表/标题之间的空行、首尾空行）必须逐字节保留。
 */
class BlankLineRoundTripTest {

    private fun roundTrip(body: String): String = blocksToContent(parseBlocks(body))

    @Test
    fun `plain paragraph with one blank line survives`() {
        val body = "第一段\n\n第二段"
        assertEquals(body, roundTrip(body))
    }

    @Test
    fun `plain paragraph with two blank lines survives`() {
        val body = "第一段\n\n\n第二段"
        assertEquals(body, roundTrip(body))
    }

    @Test
    fun `blank line between two bullets survives`() {
        val body = "- 列表一\n\n- 列表二"
        assertEquals(body, roundTrip(body))
    }

    @Test
    fun `blank line between heading and body survives`() {
        val body = "## 标题\n\n正文段落"
        assertEquals(body, roundTrip(body))
    }

    @Test
    fun `leading and trailing blank lines survive`() {
        val body = "\n\n正文段落\n\n"
        assertEquals(body, roundTrip(body))
    }

    @Test
    fun `edited block keeps its blank lines through marker serialization`() {
        val body = "第一段\n\n第二段"
        val blocks = parseBlocks(body).map { b ->
            if (b is Block.Text) {
                // 模拟用户真正编辑过该块：source 被清空，回写走 serializeRichText。
                b.copy(value = TextFieldValue(b.value.text), source = null, sourceText = null)
            } else b
        }
        assertEquals(body, blocksToContent(blocks))
    }
}
