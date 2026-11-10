package com.yournote.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * UI test for the manual tag dialog — the place users actually add tags.
 * It drives the real composable, so a regression in the dialog (field not
 * wired, "+" ignored, Save dropping the typed tag) fails here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EditTagsDialogUiTest {

    @get:Rule
    val compose = createComposeRule()

    private val strings = ChineseStrings

    private fun showDialog(
        existing: List<String>,
        onConfirm: (List<String>) -> Unit
    ) {
        compose.setContent {
            MaterialTheme {
                EditTagsDialog(
                    strings = strings,
                    initialTags = existing,
                    primary = Color(0xFF00796B),
                    subtextColor = Color.Gray,
                    onDismiss = {},
                    onConfirm = onConfirm
                )
            }
        }
    }

    @Test
    fun `typing a tag without pressing plus still saves it`() {
        var confirmed: List<String>? = null
        showDialog(emptyList()) { confirmed = it }

        compose.onNodeWithText(strings.noTags).assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("工作")
        compose.onNodeWithText(strings.templateSave).performClick()

        assertEquals(listOf("工作"), confirmed)
    }

    @Test
    fun `plus button adds the tag and save returns both`() {
        var confirmed: List<String>? = null
        showDialog(listOf("工作")) { confirmed = it }

        compose.onNodeWithText("#工作").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("灵感")
        compose.onNodeWithContentDescription(strings.addTag).performClick()
        // After "+" the field is cleared and the new chip shows up.
        compose.onNodeWithText("#灵感").assertIsDisplayed()
        compose.onNodeWithText(strings.templateSave).performClick()

        assertEquals(listOf("工作", "灵感"), confirmed)
    }

    @Test
    fun `removing a tag and saving drops it`() {
        var confirmed: List<String>? = null
        showDialog(listOf("工作", "灵感")) { confirmed = it }

        // First delete button belongs to the first chip.
        compose.onAllNodesWithContentDescription(strings.delete)[0].performClick()
        compose.onNodeWithText(strings.templateSave).performClick()

        assertEquals(listOf("灵感"), confirmed)
    }

    @Test
    fun `leading hash and duplicates are normalized`() {
        var confirmed: List<String>? = null
        showDialog(listOf("工作")) { confirmed = it }

        compose.onNode(hasSetTextAction()).performTextInput("#工作")
        compose.onNodeWithContentDescription(strings.addTag).performClick()
        compose.onNodeWithText(strings.templateSave).performClick()

        assertEquals(listOf("工作"), confirmed)
    }
}
