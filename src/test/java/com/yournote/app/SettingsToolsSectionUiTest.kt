package com.yournote.app

import android.app.Application
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import android.os.Looper
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowToast

/**
 * The home three-dot menu used to carry eleven entries. It now keeps only
 * search / settings / trash, and every other tool moved into Settings.
 *
 * This test drives the real SettingsScreen: it asserts each moved tool is
 * rendered in the "Tools" section, and that tapping one sends the matching
 * request to the view model (which is how the list screen learns to open its
 * sheet). A wiring regression — a row dropped, or requestTool called with the
 * wrong key — fails here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w480dp-h3600dp")
class SettingsToolsSectionUiTest {

    @get:Rule
    val compose = createComposeRule()

    private val strings = ChineseStrings
    private lateinit var app: Application
    private lateinit var vm: NotesViewModel
    private lateinit var settingsManager: SettingsManager
    private lateinit var themeState: AppThemeState

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        // Keep the bundled guide import out of this test database.
        app.getSharedPreferences("yournote_imports", Context.MODE_PRIVATE)
            .edit().putBoolean("guide_user_removed", true).commit()
        vm = NotesViewModel(app)
        settingsManager = SettingsManager(app)
        settingsManager.dailyNoteEnabled = true
        themeState = AppThemeState(settingsManager)
        themeState.language = "zh"
    }

    private fun showSettings(onNavigateUp: () -> Unit = {}) {
        compose.setContent {
            MaterialTheme {
                SettingsScreen(
                    onNavigateUp = onNavigateUp,
                    themeState = themeState,
                    settingsManager = settingsManager,
                    viewModel = vm
                )
            }
        }
    }

    /** LazyColumn only composes visible rows, so scroll the row in first. */
    private fun scrollTo(title: String) {
        if (compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()) return
        compose.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText(title))
    }

    private fun requestFromTap(title: String): String {
        scrollTo(title)
        compose.onNodeWithText(title).performClick()
        return runBlocking { withTimeout(5_000) { vm.toolRequestEvents.first() } }
    }

    @Test
    fun `tools section holds every entry moved out of the home menu`() {
        showSettings()

        compose.onNodeWithText(strings.toolsSection).assertIsDisplayed()
        for (title in listOf(
            strings.dailyNote,
            strings.tasks,
            strings.commandPalette,
            strings.graphMenu,
            strings.stats,
            strings.askMyNotes,
            strings.addRssFeed,
            strings.refreshFeeds
        )) {
            scrollTo(title)
            compose.onNodeWithText(title).assertExists()
        }
    }

    @Test
    fun `daily note entry is offered once in the tools section`() {
        showSettings()

        compose.onNodeWithText(strings.toolsSection).assertIsDisplayed()
        // The old on/off switch row is gone, so exactly one node carries it.
        assertEquals(1, compose.onAllNodesWithText(strings.dailyNote).fetchSemanticsNodes().size)
        compose.onNodeWithText(strings.tasks).assertIsDisplayed()
    }

    @Test
    fun `tapping a tool requests its sheet and leaves the settings page`() {
        var navigatedUp = false
        showSettings { navigatedUp = true }

        assertEquals("tasks", requestFromTap(strings.tasks))
        assertTrue("tapping a tool must leave Settings", navigatedUp)
    }

    @Test
    fun `every tool maps to its own request key`() {
        showSettings()
        assertEquals("palette", requestFromTap(strings.commandPalette))
        assertEquals("graph", requestFromTap(strings.graphMenu))
        assertEquals("stats", requestFromTap(strings.stats))
        assertEquals("ask", requestFromTap(strings.askMyNotes))
        assertEquals("addFeed", requestFromTap(strings.addRssFeed))
        assertEquals("refreshFeeds", requestFromTap(strings.refreshFeeds))
    }

    @Test
    fun `daily note row requests the dated note`() {
        showSettings()
        assertEquals("daily", requestFromTap(strings.dailyNote))
    }

    @Test
    fun `app name row opens the about story and can be dismissed`() {
        showSettings()

        scrollTo(strings.appName)
        compose.onNodeWithText(strings.appName).performClick()
        compose.onNodeWithText(strings.aboutStoryTitle).assertExists()

        compose.onNodeWithText(strings.close).performClick()
        assertEquals(0, compose.onAllNodesWithText(strings.aboutStoryTitle).fetchSemanticsNodes().size)
    }

    @Test
    fun `control clear notes row still opens its dialog`() {
        showSettings()
        compose.onNodeWithText(strings.clear).performClick()
        compose.onNodeWithText(strings.clearConfirmTitle).assertExists()
    }
}
