package com.yournote.app

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The editor stores inline styling as spans and rebuilds the note body with
 * serializeRichText (spans -> ** / * / ~~). BasicTextField returns a plain
 * value on every callback, so a caret move used to erase the spans and the
 * next save wrote the line back without its markers - a tap silently changed
 * the note. These checks pin the span carry-over and the resulting body text.
 */
class RichTextRoundTripTest {

    private fun styled(text: String) = parseRichText(text)
    private fun bodyOf(merged: TextFieldValue) = serializeRichText(merged.annotatedString)

    @Test
    fun `caret move on a bold line saves the line unchanged`() {
        // serializeRichText cannot re-derive ** from a single-asterisk parse, so
        // the save path must fall back to the block's parse-time source.
        val blocks = parseBlocks("**加粗**普通文字")
        val tapped = blocks.map { b ->
            if (b is Block.Text) {
                b.copy(value = TextFieldValue(b.value.text, selection = TextRange(6)))
            } else b
        }
        assertEquals("**加粗**普通文字", blocksToContent(tapped))
    }

    @Test
    fun `caret move keeps italic and strike markers`() {
        val prev = styled("*斜* 与 ~~删~~")
        val merged = mergeTextFieldValue(prev, TextFieldValue(prev.text, selection = TextRange(0)))
        assertEquals("*斜* 与 ~~删~~", bodyOf(merged))
    }

    @Test
    fun `typing at the end keeps the bold run`() {
        val prev = styled("**重点**")
        val merged = mergeTextFieldValue(prev, TextFieldValue("重点补一句", selection = TextRange(5)))
        assertEquals("**重点**补一句", bodyOf(merged))
    }

    @Test
    fun `typing before the run shifts it`() {
        val prev = styled("**重点**")
        val merged = mergeTextFieldValue(prev, TextFieldValue("开头重点", selection = TextRange(2)))
        assertEquals("开头**重点**", bodyOf(merged))
    }

    @Test
    fun `plain text stays plain`() {
        val merged = mergeTextFieldValue(null, TextFieldValue("普通一行", selection = TextRange(4)))
        assertEquals("普通一行", bodyOf(merged))
    }

    @Test
    fun `caret move does not alter the text itself`() {
        val prev = styled("**加粗**普通")
        val merged = mergeTextFieldValue(prev, TextFieldValue(prev.text, selection = TextRange(3)))
        assertEquals(prev.text, merged.text)
    }
}
