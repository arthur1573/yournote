package com.yournote.app

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue as InputValue
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Opening the keyboard focuses the editor and the field reports a value change
 * even when only the caret moved. The body must survive that untouched: these
 * tests push a body through the editor model and compare byte for byte.
 */
class NoteBodyStabilityTest {

    private val body = """
        ## 一、先活下来
        这段是**重点**，不要丢标记。
        - 列表第一项
        - 列表第二项
        ~~划掉的话~~
        普通一行 #不是标签
    """.trimIndent()

    @Test
    fun `parsing then saving a note keeps every byte`() {
        val blocks = parseBlocks(body)
        assertEquals(body, blocksToContent(blocks))
    }

    @Test
    fun `caret move does not rewrite bold or list lines`() {
        val blocks = parseBlocks(body).map { b ->
            if (b is Block.Text) {
                // What BasicTextField hands back on focus/tap: same text, no spans.
                b.copy(value = InputValue(b.value.text, selection = TextRange(0)))
            } else b
        }
        assertEquals(body, blocksToContent(blocks))
    }

    @Test
    fun `editing a line still goes through marker serialization`() {
        val blocks = parseBlocks("- 一项\n普通").map { b ->
            if (b is Block.Text && b.value.text == "- 一项") {
                b.copy(value = InputValue("- 一项改过", selection = TextRange(5)))
            } else b
        }
        assertEquals("- 一项改过\n普通", blocksToContent(blocks))
    }
}
