package com.yournote.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Debug mode must record every tap, and the tap recorder must be invisible to
 * the app itself. Two things are easy to get wrong and both are covered:
 *
 *  1. an observer on the initial pointer pass that consumes events would
 *     break every button in the app — so the click handler is asserted to
 *     still fire while the tap is logged;
 *  2. the log line must contain fixed fields only — no note titles, no note
 *     bodies, no input text — otherwise debug mode would leak note content.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w480dp-h3600dp")
class DebugTapLogTest {

    @get:Rule
    val rule = createComposeRule()

    @Before
    fun resetLog() {
        // start() clears the in-memory buffer and turns recording on.
        DebugLog.start(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun tapIsLoggedWhileTheButtonStillReceivesTheClick() {
        var clicked = 0
        rule.setContent {
            Box(Modifier.fillMaxSize().debugTapLog(true) { "test-route" }) {
                Button(onClick = { clicked += 1 }, modifier = Modifier.testTag("btn")) {
                    Text("导入")
                }
            }
        }
        rule.onNodeWithTag("btn").performClick()
        rule.waitForIdle()

        // The observer must not swallow the gesture.
        assertEquals(1, clicked)

        val taps = DebugLog.text().lines().filter { it.contains("[tap]") }
        assertEquals(1, taps.size)
        assertTrue(taps.first().contains("route=test-route"))
        assertTrue(taps.first().contains("size="))
        assertTrue(DebugLog.tapCount >= 1)
    }

    @Test
    fun disabledDebugModeLogsNothingButClicksStillWork() {
        DebugLog.stop()
        var clicked = 0
        rule.setContent {
            Box(Modifier.fillMaxSize().debugTapLog(false) { "test-route" }) {
                Button(onClick = { clicked += 1 }, modifier = Modifier.testTag("btn")) {
                    Text("导入")
                }
            }
        }
        rule.onNodeWithTag("btn").performClick()
        rule.waitForIdle()

        assertEquals(1, clicked)
        assertFalse(DebugLog.text().contains("[tap]"))
        assertEquals(0, DebugLog.tapCount)
    }

    @Test
    fun tapLineCarriesOnlyPositionalFields() {
        DebugLog.tap(
            route = "editor",
            xDp = 120,
            yDp = 640,
            widthDp = 393,
            heightDp = 851,
            durationMs = 110,
            moveDp = 2
        )
        val line = DebugLog.text().lines().first { it.contains("[tap]") }
        // A note body or title would break this shape: the line has no free
        // text slot, only the route id plus numeric gesture data.
        assertTrue(
            line,
            Regex(""".*\[tap] route=[A-Za-z0-9_\-]+ x=\d+dp y=\d+dp size=\d+x\d+dp dur=\d+ms move=\d+dp #\d+""")
                .matches(line)
        )
        assertTrue(line.contains("route=editor"))
        assertTrue(line.contains("x=120dp"))
        assertTrue(line.contains("y=640dp"))
    }

    /**
     * A coordinate-only tap line cannot say WHICH button was pressed. The
     * control names itself with a fixed id while it handles the click, so the
     * log pairs "tap at x=120 y=640" with "editor.cmd:bold".
     */
    @Test
    fun buttonActivationIsLoggedWithItsFixedId() {
        var clicked = 0
        rule.setContent {
            Box(Modifier.fillMaxSize().debugTapLog(true) { "test-route" }) {
                Button(
                    onClick = { DebugLog.action("editor.cmd:bold"); clicked += 1 },
                    modifier = Modifier.testTag("btn")
                ) { Text("加粗") }
            }
        }
        rule.onNodeWithTag("btn").performClick()
        rule.waitForIdle()

        assertEquals(1, clicked)
        val btnLines = DebugLog.text().lines().filter { it.contains("[btn]") }
        assertEquals(1, btnLines.size)
        assertTrue(
            "expected a stable id, not screen text: ${btnLines.first()}",
            Regex(""".*\[btn] label=editor\.cmd:bold #\d+""").matches(btnLines.first())
        )
        assertEquals(1, DebugLog.actionCount)
    }

    @Test
    fun disabledDebugModeLogsNoButtonActivation() {
        DebugLog.stop()
        DebugLog.action("editor.more")
        assertFalse(DebugLog.text().contains("[btn]"))
        assertEquals(0, DebugLog.actionCount)
    }

    @Test
    fun repeatedSameSpotTapWithinTheThrottleWindowIsCollapsedOnce() {
        repeat(3) {
            DebugLog.tap("list", 10, 20, 400, 900, 90, 1)
        }
        val taps = DebugLog.text().lines().filter { it.contains("[tap]") }
        assertEquals(1, taps.size)
        assertEquals(1, DebugLog.tapCount)
    }
}
