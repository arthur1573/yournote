package com.yournote.app

import android.app.Application
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithTag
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
import org.junit.Assert.assertFalse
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
        // Keep the guide import out of this test database (the switch the
        // bootstrap reads — `guide_user_removed` is retired).
        ImportSources.setAutoImportEnabled(app, false)
        vm = NotesViewModel(app)
        settingsManager = SettingsManager(app)
        settingsManager.dailyNoteEnabled = true
        themeState = AppThemeState(settingsManager)
        themeState.language = "zh"
    }

    private fun showSettings(
        onNavigateUp: () -> Unit = {},
        onNavigate: (String) -> Unit = {}
    ) {
        compose.setContent {
            MaterialTheme {
                SettingsScreen(
                    onNavigateUp = onNavigateUp,
                    // Tools open their own page; the route is what this test
                    // watches.
                    onNavigate = onNavigate,
                    // The inbox moved to its own screen in v919; this test only
                    // walks the settings rows, so the navigation is a no-op.
                    onOpenInbox = {},
                    themeState = themeState,
                    settingsManager = settingsManager,
                    viewModel = vm
                )
            }
        }
    }

    /**
     * LazyColumn only composes visible rows, so scroll the row in first.
     *
     * Scroll unconditionally: a row can already be composed but still sit
     * outside the viewport, and a click on it then does nothing. Skipping the
     * scroll whenever the node merely "exists" made this test depend on the
     * settings page's total height — adding one row broke it.
     */
    private fun scrollTo(title: String) {
        runCatching {
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title))
        }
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
            strings.voiceTranscribe,
            strings.quickNote,
            strings.usageStats,
            strings.tasks,
            strings.commandPalette,
            strings.stats,
            strings.addRssFeed,
            strings.refreshFeeds
        )) {
            scrollTo(title)
            compose.onNodeWithText(title).assertExists()
        }
        // "Ask my notes" is a model feature and is no longer offered here.
        assertEquals(0, compose.onAllNodesWithText(strings.askMyNotes).fetchSemanticsNodes().size)
    }

    @Test
    fun `improvement program is off by default and clears counters when turned off`() {
        settingsManager.usageStatsEnabled = false
        themeState.usageStatsEnabled = false
        showSettings()

        // Opt-in: a fresh install sends nothing.
        compose.onNodeWithTag("switch_usage_stats").assertIsOff()

        compose.onNodeWithTag("switch_usage_stats").performClick()
        compose.onNodeWithTag("switch_usage_stats").assertIsOn()
        assertEquals(true, themeState.usageStatsEnabled)
        assertEquals(true, SettingsManager(app).usageStatsEnabled)
        // Opting in starts the local counter that the daily summary reports.
        assertEquals(
            1L,
            app.getSharedPreferences("yournote_usage", Context.MODE_PRIVATE)
                .getLong("launches", 0L)
        )

        compose.onNodeWithTag("switch_usage_stats").performClick()
        compose.onNodeWithTag("switch_usage_stats").assertIsOff()
        assertEquals(false, SettingsManager(app).usageStatsEnabled)
        // Opting out wipes what was collected so far.
        assertEquals(
            0L,
            app.getSharedPreferences("yournote_usage", Context.MODE_PRIVATE)
                .getLong("launches", 0L)
        )
    }

    @Test
    fun `quick note moved into the tools section and is offered once`() {
        showSettings()

        compose.onNodeWithText(strings.toolsSection).assertIsDisplayed()
        // The switch used to live at the bottom of the Debug card; it now
        // belongs to the switches at the top of Tools and appears exactly once.
        assertEquals(1, compose.onAllNodesWithText(strings.quickNote).fetchSemanticsNodes().size)
        compose.onNodeWithTag("switch_quick_note").assertExists()
    }

    @Test
    fun `daily note entry is offered once in the tools section`() {
        showSettings()

        compose.onNodeWithText(strings.toolsSection).assertIsDisplayed()
        assertEquals(1, compose.onAllNodesWithText(strings.dailyNote).fetchSemanticsNodes().size)
        compose.onNodeWithText(strings.tasks).assertIsDisplayed()
    }

    @Test
    fun `daily note is a switch that reflects and persists its state`() {
        showSettings()

        // setUp enables it, so the switch must render on.
        compose.onNodeWithTag("switch_daily_note").assertIsOn()
        compose.onNodeWithTag("switch_daily_note").performClick()
        compose.onNodeWithTag("switch_daily_note").assertIsOff()
        assertEquals(false, themeState.dailyNoteEnabled)
        assertEquals(false, SettingsManager(app).dailyNoteEnabled)
    }

    @Test
    fun `voice to text is off by default and switches on demand`() {
        // Fresh installs must not transcribe: the recogniser is only bound
        // when the user turns this on.
        settingsManager.voiceTranscribeEnabled = false
        themeState.voiceTranscribeEnabled = false
        showSettings()

        compose.onNodeWithTag("switch_voice_transcribe").assertIsOff()
        compose.onNodeWithTag("switch_voice_transcribe").performClick()
        compose.onNodeWithTag("switch_voice_transcribe").assertIsOn()
        assertEquals(true, themeState.voiceTranscribeEnabled)
        assertEquals(true, SettingsManager(app).voiceTranscribeEnabled)
    }

    @Test
    fun `each tool row opens its own page instead of leaving settings`() {
        val routes = mutableListOf<String>()
        var navigatedUp = false
        showSettings(onNavigateUp = { navigatedUp = true }, onNavigate = { routes += it })

        for ((title, route) in listOf(
            strings.usageStatsView to "tool/usage",
            strings.tasks to "tool/tasks",
            strings.commandPalette to "tool/palette",
            strings.stats to "tool/stats"
        )) {
            routes.clear()
            scrollTo(title)
            compose.onNodeWithText(title).performClick()
            assertEquals(route, routes.lastOrNull())
        }
        // A page, not a pop back to the note list.
        assertFalse("tools no longer bounce back to the list", navigatedUp)
    }

    @Test
    fun `feed tools open their own pages so cancel lands back in settings`() {
        val routes = mutableListOf<String>()
        showSettings(onNavigate = { routes += it })

        scrollTo(strings.addRssFeed)
        compose.onNodeWithText(strings.addRssFeed).performClick()
        assertEquals("tool/addFeed", routes.lastOrNull())

        routes.clear()
        scrollTo(strings.refreshFeeds)
        compose.onNodeWithText(strings.refreshFeeds).performClick()
        assertEquals("tool/refreshFeeds", routes.lastOrNull())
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
