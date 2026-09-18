package com.yournote.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Functional smoke tests for the main screen, executed on the JVM with
 * Robolectric (no emulator needed). Verifies that the app really starts:
 * Activity boots, Compose renders, core UI affordances exist.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class RobolectricSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainScreen_showsNotesTab() {
        // The main list shows the tab row (All / #tags / Daily…).
        composeRule.onNodeWithText("All").assertIsDisplayed()
    }

    @Test
    fun mainScreen_showsNewNoteButton() {
        // The new-note button is an icon (contentDescription "New Note" in
        // the default en-US locale), not a "+" text node.
        composeRule.onNodeWithContentDescription("New Note").assertIsDisplayed()
    }

    @Test
    fun mainScreen_showsMoreEntry() {
        // The More / settings entry must be present.
        composeRule.onNodeWithContentDescription("More").assertIsDisplayed()
    }
}
